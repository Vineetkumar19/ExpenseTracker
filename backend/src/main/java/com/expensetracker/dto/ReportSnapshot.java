package com.expensetracker.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * The month's figures, embedded as JSON inside the generated PDF report's
 * metadata so the report can be read back later without a database.
 *
 * <p>This exists because the hosted database is wiped roughly monthly, which
 * makes any year-spanning view impossible from stored rows alone. Each monthly
 * PDF therefore carries its own numbers, and comparing two months is a matter
 * of reading two files - no history in the database required.
 *
 * <p>Kept deliberately small and flat: it is serialised into a PDF metadata
 * field, not a general-purpose API payload.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportSnapshot {

    /** Schema marker, so a future format change can be detected rather than mis-read. */
    public static final String CURRENT_VERSION = "paisa-report-1";

    private String version;

    /** yyyy-MM */
    private String month;

    /** Human label, e.g. "August 2026". */
    private String monthLabel;

    private BigDecimal income;
    private BigDecimal totalExpense;
    private BigDecimal recurringCost;
    private BigDecimal variableSpent;
    private BigDecimal remainingBalance;

    private int transactionCount;

    private List<NamedAmount> categories;
    private List<NamedAmount> merchants;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NamedAmount {
        private String name;
        private BigDecimal amount;
        /** Share of the month's expense, 0-100. Only meaningful for categories. */
        private double percent;
    }
}
