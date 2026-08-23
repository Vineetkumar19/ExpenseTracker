package com.expensetracker.ingest;

import com.expensetracker.entity.IngestionChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Channel-agnostic inbound message handed to the parser. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RawMessage {
    private String externalId;
    private IngestionChannel channel;
    /** SMS sender id, or email From address. */
    private String sender;
    /** Email subject; null for SMS. */
    private String subject;
    private String body;
    private LocalDateTime receivedAt;
}
