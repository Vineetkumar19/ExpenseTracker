package com.expensetracker.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Highlights {
    private String month;
    private TopCategory topCategory;
    private TopMerchant topMerchant;
    private HighestSpendDay highestSpendDay;
    private TransactionResponse largestTransaction;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopCategory {
        private String name;
        private java.math.BigDecimal amount;
        private double percent;
        private double changeVsPrevMonth;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopMerchant {
        private String name;
        private java.math.BigDecimal amount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighestSpendDay {
        private String date;
        private java.math.BigDecimal amount;
    }
}
