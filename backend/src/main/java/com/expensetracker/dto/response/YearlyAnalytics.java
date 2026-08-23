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
public class YearlyAnalytics {
    private Integer year;
    private List<YearlyRow> rows;
    private BigDecimal totalIncome;
    private BigDecimal totalExpense;
    private BigDecimal totalRecurring;
    private BigDecimal totalVariable;
    private BigDecimal averageMonthlySpend;
    private String highestSpendMonth;
    private List<CategoryTotal> categoryTotals;
}
