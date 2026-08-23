package com.expensetracker.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutoImportStatusResponse {

    // --- SMS (primary channel) ---
    private boolean smsConfigured;
    private long smsRuleCount;
    private LocalDateTime lastSmsReceivedAt;

    // --- Email (secondary channel) ---
    private boolean emailConfigured;
    private boolean emailEnabled;
    private String emailAddress;
    private int emailPollIntervalMinutes;
    private LocalDateTime emailLastSyncAt;
    private String emailLastSyncResult;
    private String emailLastError;
    private boolean emailSyncInProgress;
    private long emailRuleCount;

    // --- Totals ---
    private long transactionsImported;
}
