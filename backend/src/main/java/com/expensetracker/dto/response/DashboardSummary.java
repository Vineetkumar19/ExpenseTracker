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
public class DashboardSummary {
    private String month;
    private BigDecimal income;
    private BigDecimal totalExpense;
    private BigDecimal recurringCommitted;
    private BigDecimal variableAllowance;
    private BigDecimal variableSpent;
    private BigDecimal variableRemaining;
    private BigDecimal totalBudget;
    private List<TransactionResponse> recentTransactions;
    private List<RecurringPaymentResponse> upcomingRecurring;
}
