package com.expensetracker.ingest;

import com.expensetracker.entity.*;
import com.expensetracker.repository.IngestionRuleRepository;
import com.expensetracker.repository.ProcessedMessageRepository;
import com.expensetracker.repository.TransactionRepository;
import com.expensetracker.service.CategoryPredictionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * The single place where an auto-imported message becomes (or doesn't become)
 * a transaction. Both the SMS endpoint and the email poller call
 * {@link #ingest(RawMessage)}, so de-duplication rules are identical
 * regardless of which channel a payment arrives on.
 *
 * <p>Channel precedence: SMS &gt; EMAIL. Every bank sends a transaction SMS,
 * but only some email every payment, so an SMS is treated as the authoritative
 * record. If email got there first, the SMS upgrades that row in place rather
 * than creating a second one. A MANUAL row always wins - we never overwrite
 * something the user typed themselves.
 *
 * <p>Each message is processed in its own transaction ({@code REQUIRES_NEW})
 * so one bad message can't roll back an entire sync run.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionIngestService {

    private final TransactionRepository transactionRepository;
    private final ProcessedMessageRepository processedMessageRepository;
    private final IngestionRuleRepository ingestionRuleRepository;
    private final CategoryPredictionService categoryPredictionService;
    private final MessageParser messageParser;

    /** How far either side of the message date we look for the same payment. */
    @Value("${app.ingest.dedup-window-days:3}")
    private int dedupWindowDays;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ProcessStatus ingest(RawMessage message) {
        String externalId = truncate(message.getExternalId(), 191);
        if (externalId == null || externalId.isBlank()) {
            log.warn("Refusing to ingest a message with no external id");
            return ProcessStatus.ERROR;
        }

        // Idempotency gate - the same email or re-delivered SMS is a no-op.
        if (processedMessageRepository.existsByExternalId(externalId)) {
            return ProcessStatus.DUPLICATE;
        }

        List<IngestionRule> rules = ingestionRuleRepository.findByActiveTrueAndChannel(message.getChannel());
        ParseOutcome outcome = messageParser.parse(message, rules);

        if (!outcome.isSuccess()) {
            record(message, externalId, outcome.getRejectionStatus(), outcome.getRule(), null, outcome.getDetail());
            return outcome.getRejectionStatus();
        }

        Transaction existing = findDuplicate(outcome, message.getChannel());
        if (existing != null) {
            return handleExisting(existing, outcome, message, externalId);
        }

        Transaction created = createTransaction(outcome, message, externalId);
        record(message, externalId, ProcessStatus.CREATED, outcome.getRule(), created.getId(),
                String.format("Created %s of %s for \"%s\".",
                        outcome.getType(), outcome.getAmount().toPlainString(), created.getMerchant()));
        return ProcessStatus.CREATED;
    }

    /**
     * A duplicate is the same amount, same direction, within the dedup window.
     * Merchant text differs wildly between an SMS and an email for the same
     * payment, so it deliberately is not part of the match.
     */
    private Transaction findDuplicate(ParseOutcome outcome, IngestionChannel channel) {
        LocalDate from = outcome.getDate().minusDays(dedupWindowDays);
        LocalDate to = outcome.getDate().plusDays(dedupWindowDays);
        List<Transaction> candidates = transactionRepository
                .findByAmountAndTypeAndDateBetween(outcome.getAmount(), outcome.getType(), from, to);
        if (candidates.isEmpty()) return null;

        // Prefer the closest-dated candidate so repeated identical payments
        // (e.g. the same ₹50 twice in a week) pair up sensibly.
        return candidates.stream()
                .min((a, b) -> Long.compare(
                        Math.abs(a.getDate().toEpochDay() - outcome.getDate().toEpochDay()),
                        Math.abs(b.getDate().toEpochDay() - outcome.getDate().toEpochDay())))
                .orElse(null);
    }

    private ProcessStatus handleExisting(Transaction existing, ParseOutcome outcome,
                                          RawMessage message, String externalId) {
        TransactionSource existingSource = existing.effectiveSource();

        boolean smsUpgradingEmail = message.getChannel() == IngestionChannel.SMS
                && existingSource == TransactionSource.EMAIL;

        if (smsUpgradingEmail) {
            existing.setSource(TransactionSource.SMS);
            existing.setExternalRef(externalId);
            existing.setPaymentSource(buildPaymentSource(outcome.getRule(), IngestionChannel.SMS));
            // SMS merchant text is usually the cleaner of the two.
            existing.setMerchant(truncate(outcome.getMerchant(), 160));
            existing.setNote("Auto-imported from SMS (replaced earlier email match)");
            transactionRepository.save(existing);

            record(message, externalId, ProcessStatus.UPGRADED, outcome.getRule(), existing.getId(),
                    "SMS took over an existing email-imported transaction of "
                            + outcome.getAmount().toPlainString() + ".");
            return ProcessStatus.UPGRADED;
        }

        String reason = switch (existingSource) {
            case MANUAL -> "You already entered this transaction manually.";
            case SMS -> "Already imported from SMS.";
            case EMAIL -> "Already imported from email.";
        };
        record(message, externalId, ProcessStatus.DUPLICATE, outcome.getRule(), existing.getId(), reason);
        return ProcessStatus.DUPLICATE;
    }

    private Transaction createTransaction(ParseOutcome outcome, RawMessage message, String externalId) {
        IngestionRule rule = outcome.getRule();
        Category category = rule.getDefaultCategory() != null
                ? rule.getDefaultCategory()
                : categoryPredictionService.predict(outcome.getMerchant()).orElse(null);

        Transaction txn = Transaction.builder()
                .date(outcome.getDate())
                .amount(outcome.getAmount())
                .type(outcome.getType())
                .merchant(truncate(outcome.getMerchant(), 160))
                .category(category)
                .paymentSource(buildPaymentSource(rule, message.getChannel()))
                .note("Auto-imported from " + (message.getChannel() == IngestionChannel.SMS ? "SMS" : "email"))
                .source(message.getChannel() == IngestionChannel.SMS
                        ? TransactionSource.SMS : TransactionSource.EMAIL)
                .externalRef(externalId)
                .build();

        return transactionRepository.save(txn);
    }

    /** e.g. "SBI (SMS)" - always trimmed to the column width. */
    private String buildPaymentSource(IngestionRule rule, IngestionChannel channel) {
        String suffix = channel == IngestionChannel.SMS ? " (SMS)" : " (Email)";
        String name = rule.getName() == null ? "Bank" : rule.getName();
        int room = 60 - suffix.length();
        if (name.length() > room) {
            name = name.substring(0, room);
        }
        return name + suffix;
    }

    private void record(RawMessage message, String externalId, ProcessStatus status,
                         IngestionRule rule, Long transactionId, String detail) {
        try {
            ProcessedMessage entry = ProcessedMessage.builder()
                    .externalId(externalId)
                    .channel(message.getChannel())
                    .subject(truncate(message.getSubject(), 300))
                    .sender(truncate(defaultIfBlank(message.getSender(), "unknown"), 200))
                    .receivedAt(message.getReceivedAt())
                    .status(status)
                    .matchedRuleName(rule != null ? truncate(rule.getName(), 100) : null)
                    .transactionId(transactionId)
                    .detail(truncate(detail, 500))
                    .build();
            processedMessageRepository.save(entry);
        } catch (DataIntegrityViolationException e) {
            // Two deliveries of the same message racing each other - harmless.
            log.debug("Processed-message row already exists for {}", externalId);
        }
    }

    private String defaultIfBlank(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }

    /** Stable id for an SMS, which has no Message-ID of its own. */
    public static String smsExternalId(String sender, String body, java.time.LocalDateTime receivedAt) {
        String basis = (sender == null ? "" : sender.toLowerCase(Locale.ROOT)) + "|"
                + (body == null ? "" : body.trim()) + "|"
                + (receivedAt == null ? "" : receivedAt.toString());
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(basis.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("sms-");
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed present on every JVM; this is unreachable.
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
