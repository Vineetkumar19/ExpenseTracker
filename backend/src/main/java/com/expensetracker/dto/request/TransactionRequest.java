package com.expensetracker.dto.request;

import com.expensetracker.entity.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class TransactionRequest {

    @NotNull
    private LocalDate date;

    @NotNull
    @Positive
    private BigDecimal amount;

    @NotNull
    private TransactionType type;

    @NotBlank
    private String merchant;

    private Long categoryId;

    @NotBlank
    private String paymentSource;

    private String note;

    private Long recurringId;

    /** Explicit opt-in to blanking the category on update (null alone means "leave it"). */
    private boolean clearCategory;

    /** Explicit opt-in to unlinking from a recurring rule on update. */
    private boolean clearRecurring;
}
