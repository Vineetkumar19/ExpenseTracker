package com.expensetracker.ingest;

import com.expensetracker.entity.IngestionChannel;
import com.expensetracker.entity.ProcessStatus;
import com.expensetracker.repository.IngestionRuleRepository;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.search.ComparisonTerm;
import jakarta.mail.search.ReceivedDateTerm;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Secondary ingestion channel: polls the mailbox over IMAP and hands anything
 * it finds to {@link TransactionIngestService}. Strictly read-only - no flags
 * are set, nothing is moved or deleted.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailSyncService {

    private final IngestionRuleRepository ingestionRuleRepository;
    private final TransactionIngestService ingestService;

    @Value("${app.email.enabled:false}")
    private boolean enabled;

    @Value("${app.email.address:}")
    private String emailAddress;

    @Value("${app.email.app-password:}")
    private String appPassword;

    @Value("${app.email.imap-host:imap.gmail.com}")
    private String imapHost;

    @Value("${app.email.lookback-days:3}")
    private int lookbackDays;

    @Value("${app.email.poll-interval-minutes:5}")
    private int pollIntervalMinutes;

    @Value("${app.email.connect-timeout-ms:20000}")
    private String connectTimeoutMs;

    private final AtomicBoolean syncInProgress = new AtomicBoolean(false);
    private volatile LocalDateTime lastSyncAt;
    private volatile String lastSyncResult = "Not run yet";
    private volatile String lastError;

    public boolean isConfigured() {
        return StringUtils.hasText(emailAddress) && StringUtils.hasText(appPassword);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getPollIntervalMinutes() {
        return pollIntervalMinutes;
    }

    public LocalDateTime getLastSyncAt() {
        return lastSyncAt;
    }

    public String getLastSyncResult() {
        return lastSyncResult;
    }

    public String getLastError() {
        return lastError;
    }

    public boolean isSyncInProgress() {
        return syncInProgress.get();
    }

    public String maskedAddress() {
        if (!isConfigured()) return null;
        int at = emailAddress.indexOf('@');
        if (at <= 1) return emailAddress;
        return emailAddress.charAt(0) + "***" + emailAddress.substring(at);
    }

    @Scheduled(fixedDelayString = "${app.email.poll-interval-ms:300000}", initialDelay = 30_000)
    public void scheduledSync() {
        if (!enabled || !isConfigured()) return;
        runSync();
    }

    public String runSync() {
        if (!isConfigured()) {
            lastError = "Email sync isn't configured (missing EMAIL_ADDRESS / EMAIL_APP_PASSWORD).";
            lastSyncResult = lastError;
            return lastError;
        }
        if (!syncInProgress.compareAndSet(false, true)) {
            return "A sync is already running.";
        }

        int created = 0, upgraded = 0, skipped = 0, errored = 0;
        Store store = null;
        Folder inbox = null;
        try {
            List<com.expensetracker.entity.IngestionRule> rules =
                    ingestionRuleRepository.findByActiveTrueAndChannel(IngestionChannel.EMAIL);
            if (rules.isEmpty()) {
                lastSyncResult = "No active email rules - nothing to match against.";
                lastError = null;
                return lastSyncResult;
            }

            Properties props = new Properties();
            props.put("mail.store.protocol", "imaps");
            props.put("mail.imaps.ssl.enable", "true");
            props.put("mail.imaps.connectiontimeout", connectTimeoutMs);
            props.put("mail.imaps.timeout", connectTimeoutMs);
            props.put("mail.imaps.writetimeout", connectTimeoutMs);
            Session session = Session.getInstance(props);

            // jakarta.mail Store/Folder are not AutoCloseable, hence manual cleanup.
            store = session.getStore("imaps");
            store.connect(imapHost, emailAddress, appPassword);
            inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_ONLY);

            Date since = Date.from(Instant.now().minusSeconds((long) lookbackDays * 24 * 3600));
            Message[] messages = inbox.search(new ReceivedDateTerm(ComparisonTerm.GE, since));

            for (Message message : messages) {
                try {
                    ProcessStatus status = processMessage(message);
                    switch (status) {
                        case CREATED -> created++;
                        case UPGRADED -> upgraded++;
                        case ERROR -> errored++;
                        default -> skipped++;
                    }
                } catch (Exception e) {
                    errored++;
                    log.warn("Failed to process an email during sync", e);
                }
            }

            lastSyncResult = String.format("%d created, %d upgraded, %d skipped, %d error(s).",
                    created, upgraded, skipped, errored);
            lastError = null;
        } catch (AuthenticationFailedException e) {
            lastError = "Gmail rejected the login. Use a 16-character App Password (not your account password) "
                    + "and make sure IMAP is enabled.";
            lastSyncResult = "Sync failed - authentication error.";
            log.error("Email sync authentication failed", e);
        } catch (Exception e) {
            lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
            lastSyncResult = "Sync failed - see error.";
            log.error("Email sync failed", e);
        } finally {
            closeQuietly(inbox, store);
            lastSyncAt = LocalDateTime.now();
            syncInProgress.set(false);
        }
        return lastSyncResult;
    }

    private ProcessStatus processMessage(Message message) throws MessagingException, IOException {
        String messageId = (message instanceof MimeMessage mm) ? mm.getMessageID() : null;
        LocalDateTime receivedAt = toLocalDateTime(
                message.getReceivedDate() != null ? message.getReceivedDate() : message.getSentDate());

        if (!StringUtils.hasText(messageId)) {
            // Rare, but a mailbox can serve messages without a Message-ID.
            messageId = TransactionIngestService.smsExternalId(
                    extractFrom(message), safeSubject(message), receivedAt).replace("sms-", "mail-");
        }

        RawMessage raw = RawMessage.builder()
                .externalId(messageId)
                .channel(IngestionChannel.EMAIL)
                .sender(extractFrom(message))
                .subject(safeSubject(message))
                .body(extractText(message))
                .receivedAt(receivedAt)
                .build();

        return ingestService.ingest(raw);
    }

    private String safeSubject(Message message) {
        try {
            return message.getSubject();
        } catch (MessagingException e) {
            return null;
        }
    }

    private String extractFrom(Message message) throws MessagingException {
        Address[] from = message.getFrom();
        if (from == null || from.length == 0) return null;
        if (from[0] instanceof InternetAddress ia) {
            return ia.getAddress();
        }
        return from[0].toString();
    }

    /** Walks the MIME tree preferring text/plain, falling back to stripped HTML. */
    private String extractText(Part part) throws MessagingException, IOException {
        if (part == null) return null;
        if (part.isMimeType("text/plain")) {
            Object content = part.getContent();
            return content != null ? content.toString() : null;
        }
        if (part.isMimeType("text/html")) {
            Object content = part.getContent();
            return content != null ? stripHtml(content.toString()) : null;
        }
        if (part.isMimeType("multipart/*")) {
            Object content = part.getContent();
            if (!(content instanceof Multipart multipart)) return null;
            String htmlFallback = null;
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                if (bodyPart.isMimeType("text/plain")) {
                    Object c = bodyPart.getContent();
                    if (c != null) return c.toString();
                } else if (bodyPart.isMimeType("multipart/*") || bodyPart.isMimeType("text/html")) {
                    String nested = extractText(bodyPart);
                    if (nested != null && htmlFallback == null) htmlFallback = nested;
                }
            }
            return htmlFallback;
        }
        return null;
    }

    private String stripHtml(String html) {
        return html.replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<br\\s*/?>", "\n")
                .replaceAll("(?is)</(p|div|tr|td|h[1-6])>", "\n")
                .replaceAll("(?is)<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&#39;", "'")
                .replace("&quot;", "\"")
                .replaceAll("[ \\t]+", " ")
                .trim();
    }

    private void closeQuietly(Folder inbox, Store store) {
        if (inbox != null && inbox.isOpen()) {
            try { inbox.close(false); } catch (Exception ignored) { /* nothing useful to do */ }
        }
        if (store != null && store.isConnected()) {
            try { store.close(); } catch (Exception ignored) { /* nothing useful to do */ }
        }
    }

    private LocalDateTime toLocalDateTime(Date date) {
        if (date == null) return LocalDateTime.now();
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }
}
