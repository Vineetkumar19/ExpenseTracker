package com.expensetracker.dto.response;

import com.expensetracker.entity.Frequency;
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
public class RecurringPaymentResponse {
    private Long id;
    private String name;
    private BigDecimal amount;
    private Frequency frequency;
    private Integer dueDay;
    private Long categoryId;
    private String categoryName;
    private boolean active;
    private LocalDate startDate;
    private LocalDate endDate;
}
