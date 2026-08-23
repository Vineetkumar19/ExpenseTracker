package com.expensetracker.dto.response;

import com.expensetracker.entity.IngestionChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedMessageResponse {
    private Long id;
    private IngestionChannel channel;
    private String subject;
    private String sender;
    private LocalDateTime receivedAt;
    private String status;
    private String matchedRuleName;
    private Long transactionId;
    private String detail;
    private LocalDateTime processedAt;
}
