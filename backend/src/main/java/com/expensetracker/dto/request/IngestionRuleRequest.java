package com.expensetracker.dto.request;

import com.expensetracker.entity.IngestionChannel;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class IngestionRuleRequest {

    @NotBlank
    private String name;

    private IngestionChannel channel;

    @NotBlank
    private String senderMatch;

    @NotBlank
    private String amountRegex;

    private String merchantRegex;
    private String debitKeywords;
    private String creditKeywords;
    private String ignoreKeywords;
    private Long defaultCategoryId;
    private Boolean active;
}
