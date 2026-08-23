package com.expensetracker.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyAnalytics {
    private String month;
    private BigDecimal totalIncome;
    private BigDecimal totalExpense;
    private List<CategoryTotal> categoryTotals;
    private List<DailySpending> dailySpending;
    private List<MerchantTotal> topMerchants;
}
