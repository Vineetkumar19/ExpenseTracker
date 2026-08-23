package com.expensetracker.controller;

import com.expensetracker.dto.response.AutoImportStatusResponse;
import com.expensetracker.dto.response.ProcessedMessageResponse;
import com.expensetracker.entity.IngestionChannel;
import com.expensetracker.entity.ProcessStatus;
import com.expensetracker.ingest.EmailSyncService;
import com.expensetracker.repository.ProcessedMessageRepository;
import com.expensetracker.repository.IngestionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auto-import")
@RequiredArgsConstructor
public class AutoImportController {

    private final EmailSyncService emailSyncService;
    private final ProcessedMessageRepository processedMessageRepository;
    private final IngestionRuleRepository ingestionRuleRepository;

    @Value("${app.ingest.token:}")
    private String ingestToken;

    @GetMapping("/status")
    public AutoImportStatusResponse status() {
        List<com.expensetracker.entity.ProcessedMessage> recent =
                processedMessageRepository.findAllByOrderByProcessedAtDesc(PageRequest.of(0, 200));

        var lastSms = recent.stream()
                .filter(m -> m.getChannel() == IngestionChannel.SMS)
                .findFirst();

        long imported = recent.stream()
                .filter(m -> m.getStatus() == ProcessStatus.CREATED || m.getStatus() == ProcessStatus.UPGRADED)
                .count();

        return AutoImportStatusResponse.builder()
                .smsConfigured(StringUtils.hasText(ingestToken))
                .smsRuleCount(ingestionRuleRepository.countByChannel(IngestionChannel.SMS))
                .lastSmsReceivedAt(lastSms.map(m -> m.getProcessedAt()).orElse(null))
                .emailConfigured(emailSyncService.isConfigured())
                .emailEnabled(emailSyncService.isEnabled())
                .emailAddress(emailSyncService.maskedAddress())
                .emailPollIntervalMinutes(emailSyncService.getPollIntervalMinutes())
                .emailLastSyncAt(emailSyncService.getLastSyncAt())
                .emailLastSyncResult(emailSyncService.getLastSyncResult())
                .emailLastError(emailSyncService.getLastError())
                .emailSyncInProgress(emailSyncService.isSyncInProgress())
                .emailRuleCount(ingestionRuleRepository.countByChannel(IngestionChannel.EMAIL))
                .transactionsImported(imported)
                .build();
    }

    @PostMapping("/email/run")
    public Map<String, String> runEmailSync() {
        return Map.of("result", emailSyncService.runSync());
    }

    /**
     * Clears rejected EMAIL messages (NO_RULE_MATCH, NOT_A_TRANSACTION,
     * NO_AMOUNT, ERROR) so the next sync re-evaluates them - useful right
     * after fixing a rule pattern, since a message that was already looked
     * at is otherwise never reconsidered. Never touches CREATED/UPGRADED
     * rows, so it can't cause a re-import or duplicate.
     */
    @PostMapping("/email/retry-failed")
    public Map<String, Object> retryFailedEmails() {
        int cleared = processedMessageRepository.deleteByChannelAndStatusIn(
                IngestionChannel.EMAIL,
                List.of(ProcessStatus.NO_RULE_MATCH, ProcessStatus.NOT_A_TRANSACTION,
                        ProcessStatus.NO_AMOUNT, ProcessStatus.ERROR));
        return Map.of("cleared", cleared, "message",
                "Cleared " + cleared + " rejected email record(s). Run 'Sync email now' to re-evaluate them.");
    }

    @GetMapping("/log")
    public List<ProcessedMessageResponse> log(@RequestParam(defaultValue = "40") int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        return processedMessageRepository
                .findAllByOrderByProcessedAtDesc(PageRequest.of(0, safeLimit, Sort.unsorted()))
                .stream()
                .map(m -> ProcessedMessageResponse.builder()
                        .id(m.getId())
                        .channel(m.getChannel())
                        .subject(m.getSubject())
                        .sender(m.getSender())
                        .receivedAt(m.getReceivedAt())
                        .status(m.getStatus().name())
                        .matchedRuleName(m.getMatchedRuleName())
                        .transactionId(m.getTransactionId())
                        .detail(m.getDetail())
                        .processedAt(m.getProcessedAt())
                        .build())
                .toList();
    }
}
