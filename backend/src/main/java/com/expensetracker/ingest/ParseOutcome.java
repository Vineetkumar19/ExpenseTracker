package com.expensetracker.ingest;

import com.expensetracker.entity.IngestionRule;
import com.expensetracker.entity.ProcessStatus;
import com.expensetracker.entity.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Result of running a raw message through the rules. Either a usable
 * transaction (status == null) or a reason it was rejected.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParseOutcome {

    private boolean success;
    private ProcessStatus rejectionStatus;
    private String detail;

    private IngestionRule rule;
    private BigDecimal amount;
    private TransactionType type;
    private String merchant;
    private LocalDate date;

    public static ParseOutcome reject(ProcessStatus status, String detail, IngestionRule rule) {
        return ParseOutcome.builder()
                .success(false)
                .rejectionStatus(status)
                .detail(detail)
                .rule(rule)
                .build();
    }
}
