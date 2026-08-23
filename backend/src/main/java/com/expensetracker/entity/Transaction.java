package com.expensetracker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions", indexes = {
        @Index(name = "idx_txn_date", columnList = "txn_date"),
        @Index(name = "idx_txn_dedup", columnList = "txn_date,amount,type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "txn_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TransactionType type;

    @Column(nullable = false, length = 160)
    private String merchant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "payment_source", nullable = false, length = 60)
    private String paymentSource;

    @Column(length = 500)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurring_id")
    private RecurringPayment recurring;

    /**
     * How this row got here. Nullable for rows created before this column
     * existed; treat null as MANUAL. Drives cross-channel de-duplication.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 10)
    private TransactionSource source;

    /** externalId of the message that produced this row, when auto-imported. */
    @Column(name = "external_ref", length = 191)
    private String externalRef;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.source == null) {
            this.source = TransactionSource.MANUAL;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /** Null-safe accessor - legacy rows have no source recorded. */
    public TransactionSource effectiveSource() {
        return source == null ? TransactionSource.MANUAL : source;
    }
}
