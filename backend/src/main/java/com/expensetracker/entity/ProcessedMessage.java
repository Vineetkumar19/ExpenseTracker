package com.expensetracker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * One row per message the importer has looked at, on any channel. Doubles as
 * the idempotency ledger: externalId is unique, so re-reading the same email
 * or re-delivering the same SMS can never create a second transaction.
 */
@Entity
@Table(name = "processed_messages",
        uniqueConstraints = @UniqueConstraint(name = "uk_processed_external_id", columnNames = "external_id"),
        indexes = @Index(name = "idx_processed_at", columnList = "processed_at"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessedMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Email Message-ID, or for SMS a SHA-256 of sender+body+timestamp.
     * Kept at 191 chars so it fits a MySQL utf8mb4 unique index.
     */
    @Column(name = "external_id", nullable = false, length = 191)
    private String externalId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IngestionChannel channel;

    @Column(length = 300)
    private String subject;

    @Column(nullable = false, length = 200)
    private String sender;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private ProcessStatus status;

    @Column(name = "matched_rule_name", length = 100)
    private String matchedRuleName;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "detail", length = 500)
    private String detail;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

    @PrePersist
    void onCreate() {
        if (this.processedAt == null) {
            this.processedAt = LocalDateTime.now();
        }
    }
}
