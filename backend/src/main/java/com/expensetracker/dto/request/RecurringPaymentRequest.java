package com.expensetracker.dto.request;

import com.expensetracker.entity.Frequency;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class RecurringPaymentRequest {

    @NotBlank
    private String name;

    @NotNull
    @Positive
    private BigDecimal amount;

    private Frequency frequency;

    @Min(1)
    @Max(31)
    private Integer dueDay;

    private Long categoryId;

    private Boolean active;

    private LocalDate startDate;

    private LocalDate endDate;
}
