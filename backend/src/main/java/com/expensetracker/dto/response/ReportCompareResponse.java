package com.expensetracker.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/** Result of comparing two monthly PDF reports. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportCompareResponse {

    private String monthA;
    private String monthB;

    private BigDecimal expenseA;
    private BigDecimal expenseB;
    private BigDecimal expenseChange;
    /** Percent change in expense, A -> B. Zero when A had no spend. */
    private double expenseChangePercent;

    private BigDecimal incomeA;
    private BigDecimal incomeB;
    private BigDecimal incomeChange;

    private BigDecimal recurringA;
    private BigDecimal recurringB;

    private int transactionCountA;
    private int transactionCountB;

    private String topCategoryA;
    private String topCategoryB;

    private List<Line> categories;
    private List<Line> merchants;

    /** Plain-language read of what actually changed. */
    private String summary;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Line {
        private String name;
        private BigDecimal a;
        private BigDecimal b;
        private BigDecimal change;
        /** ONLY_A (dropped), ONLY_B (new), BOTH. */
        private String status;
    }
}
