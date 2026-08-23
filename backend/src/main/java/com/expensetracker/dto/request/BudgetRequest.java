package com.expensetracker.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class BudgetRequest {
    private Integer year;
    private Integer month;

    @NotNull
    private BigDecimal totalBudget;

    private BigDecimal recurringBudget;
}
