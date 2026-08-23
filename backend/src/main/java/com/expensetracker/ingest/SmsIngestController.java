package com.expensetracker.ingest;

import com.expensetracker.dto.request.SmsIngestRequest;
import com.expensetracker.entity.IngestionChannel;
import com.expensetracker.entity.ProcessStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;

/**
 * Inbound webhook for the phone-side SMS forwarder (see README). Guarded by a
 * shared secret rather than left open, because anything that can POST here can
 * write to the ledger.
 *
 * <p>Deliberately always answers 200 for well-formed, authenticated requests -
 * forwarder apps retry aggressively on non-2xx, and a message we chose to skip
 * is a successful outcome, not a failure.
 */
@RestController
@RequestMapping("/api/ingest")
@RequiredArgsConstructor
@Slf4j
public class SmsIngestController {

    private final TransactionIngestService ingestService;

    @Value("${app.ingest.token:}")
    private String expectedToken;

    /**
     * Accepts either a JSON body (curl/manual testing) or plain query
     * parameters (SMS-forwarder apps like MacroDroid). Query params are the
     * recommended path from a phone: real bank SMS are multi-line and often
     * contain quotes, and hand-built JSON in a mobile automation app can't
     * reliably escape either - both break JSON parsing. Query params are
     * URL-encoded automatically by the forwarder app instead, so this is far
     * more robust for real-world SMS bodies.
     */
    @PostMapping("/sms")
    public ResponseEntity<Map<String, String>> ingestSms(
            @RequestHeader(value = "X-Ingest-Token", required = false) String token,
            @RequestParam(required = false) String sender,
            @RequestParam(required = false) String body,
            @RequestParam(required = false) String receivedAt,
            @RequestBody(required = false) @Valid SmsIngestRequest request) {

        if (!StringUtils.hasText(expectedToken)) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "status", "DISABLED",
                    "message", "SMS ingest is not configured. Set INGEST_TOKEN on the backend to enable it."));
        }
        if (!constantTimeEquals(expectedToken, token)) {
            log.warn("Rejected SMS ingest with a bad or missing token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "status", "UNAUTHORIZED",
                    "message", "Invalid X-Ingest-Token header."));
        }

        // Query params win when present; JSON body is the fallback for
        // manual/curl testing.
        String effectiveSender = StringUtils.hasText(sender) ? sender : (request != null ? request.getSender() : null);
        String effectiveBody = StringUtils.hasText(body) ? body : (request != null ? request.getBody() : null);
        String rawReceivedAt = StringUtils.hasText(receivedAt) ? receivedAt : null;

        if (!StringUtils.hasText(effectiveSender) || !StringUtils.hasText(effectiveBody)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "BAD_REQUEST",
                    "message", "sender and body are required (as query params or JSON fields)."));
        }

        LocalDateTime parsed = rawReceivedAt != null
                ? tryParseTimestamp(rawReceivedAt)
                : (request != null ? request.getReceivedAt() : null);
        LocalDateTime effectiveReceivedAt = parsed != null ? parsed : LocalDateTime.now();
        // Reject absurd future timestamps from a mis-set phone clock.
        if (effectiveReceivedAt.isAfter(LocalDateTime.now().plusDays(1))) {
            effectiveReceivedAt = LocalDateTime.now();
        }

        RawMessage message = RawMessage.builder()
                .externalId(TransactionIngestService.smsExternalId(effectiveSender, effectiveBody, effectiveReceivedAt))
                .channel(IngestionChannel.SMS)
                .sender(effectiveSender)
                .body(effectiveBody)
                .receivedAt(effectiveReceivedAt)
                .build();

        ProcessStatus status = ingestService.ingest(message);
        return ResponseEntity.ok(Map.of("status", status.name()));
    }

    /** Bank SMS timestamps and forwarder-app clocks can't be relied on to
     * send one consistent format, so we try a handful and fall back to
     * "now" rather than reject a real transaction over a date parse error. */
    private static final DateTimeFormatter[] TIMESTAMP_FORMATS = {
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss", Locale.ENGLISH),
    };

    private LocalDateTime tryParseTimestamp(String raw) {
        // Epoch millis (MacroDroid can also supply this).
        if (raw.matches("\\d{10,13}")) {
            try {
                long millis = raw.length() == 10 ? Long.parseLong(raw) * 1000 : Long.parseLong(raw);
                return java.time.Instant.ofEpochMilli(millis)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDateTime();
            } catch (NumberFormatException ignored) {
                // fall through to text formats
            }
        }
        for (DateTimeFormatter fmt : TIMESTAMP_FORMATS) {
            try {
                return LocalDateTime.parse(raw, fmt);
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }
        log.warn("Could not parse SMS receivedAt '{}', using current server time instead", raw);
        return null;
    }

    private boolean constantTimeEquals(String expected, String provided) {
        if (provided == null) return false;
        return java.security.MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                provided.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
