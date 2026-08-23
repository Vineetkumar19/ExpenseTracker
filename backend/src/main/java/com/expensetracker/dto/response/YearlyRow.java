package com.expensetracker.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class YearlyRow {
    private String month;
    private BigDecimal income;
    private BigDecimal recurring;
    private BigDecimal variable;
    private BigDecimal totalExpense;
}
