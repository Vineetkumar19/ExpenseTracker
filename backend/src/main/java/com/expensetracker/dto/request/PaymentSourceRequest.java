package com.expensetracker.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PaymentSourceRequest {
    @NotBlank
    private String name;
    private Boolean active;
}
