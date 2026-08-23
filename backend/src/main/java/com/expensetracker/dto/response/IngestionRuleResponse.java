package com.expensetracker.dto.response;

import com.expensetracker.entity.IngestionChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestionRuleResponse {
    private Long id;
    private String name;
    private IngestionChannel channel;
    private String senderMatch;
    private String amountRegex;
    private String merchantRegex;
    private String debitKeywords;
    private String creditKeywords;
    private String ignoreKeywords;
    private Long defaultCategoryId;
    private String defaultCategoryName;
    private boolean active;
    private boolean seeded;
}
