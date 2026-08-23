package com.expensetracker.dto.response;

import com.expensetracker.entity.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {
    private Long id;
    private LocalDate date;
    private BigDecimal amount;
    private TransactionType type;
    private String merchant;
    private Long categoryId;
    private String categoryName;
    private String paymentSource;
    private String note;
    private Long recurringId;
}
