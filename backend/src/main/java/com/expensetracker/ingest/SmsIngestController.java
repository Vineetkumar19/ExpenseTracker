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

    @PostMapping("/sms")
    public ResponseEntity<Map<String, String>> ingestSms(
            @RequestHeader(value = "X-Ingest-Token", required = false) String token,
            @Valid @RequestBody SmsIngestRequest request) {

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

        LocalDateTime receivedAt = request.getReceivedAt() != null ? request.getReceivedAt() : LocalDateTime.now();
        // Reject absurd future timestamps from a mis-set phone clock.
        if (receivedAt.isAfter(LocalDateTime.now().plusDays(1))) {
            receivedAt = LocalDateTime.now();
        }

        RawMessage message = RawMessage.builder()
                .externalId(TransactionIngestService.smsExternalId(request.getSender(), request.getBody(), receivedAt))
                .channel(IngestionChannel.SMS)
                .sender(request.getSender())
                .body(request.getBody())
                .receivedAt(receivedAt)
                .build();

        ProcessStatus status = ingestService.ingest(message);
        return ResponseEntity.ok(Map.of("status", status.name()));
    }

    private boolean constantTimeEquals(String expected, String provided) {
        if (provided == null) return false;
        return java.security.MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                provided.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
