package com.expensetracker.dto.request;

import lombok.Data;

@Data
public class BudgetAlertRequest {
    private Integer thresholdPercent;
    private Boolean enabled;
}
