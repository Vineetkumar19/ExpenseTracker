package com.expensetracker.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ingestion_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IngestionRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Friendly bank/label, e.g. "SBI". */
    @Column(nullable = false, length = 100)
    private String name;

    /** SMS or EMAIL - the same bank usually needs one rule per channel. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IngestionChannel channel;

    /**
     * Substring matched (case-insensitive) against the SMS sender id
     * (e.g. "SBIUPI", "AXISBK", "SLICE") or the email From address
     * (e.g. "axisbank.com"). Comma-separated values are all tried.
     */
    @Column(name = "sender_match", nullable = false, length = 300)
    private String senderMatch;

    /**
     * Regex with exactly one capturing group holding the numeric amount.
     * Applied to the message body.
     */
    @Column(name = "amount_regex", nullable = false, length = 500)
    private String amountRegex;

    /** Optional regex (one capturing group) for the merchant/payee name. */
    @Column(name = "merchant_regex", length = 500)
    private String merchantRegex;

    /** Comma-separated keywords that mark the message as money going out. */
    @Column(name = "debit_keywords", length = 400)
    @Builder.Default
    private String debitKeywords = "debited,spent,paid,purchase,withdrawn,sent";

    /** Comma-separated keywords that mark the message as money coming in. */
    @Column(name = "credit_keywords", length = 400)
    @Builder.Default
    private String creditKeywords = "credited,received,refund,cashback,deposited";

    /**
     * Comma-separated keywords that disqualify a message entirely (OTPs,
     * promotions, standalone balance-check summaries). Checked before
     * anything else, so junk never becomes a transaction.
     *
     * IMPORTANT: "avl bal" / "available balance" are deliberately NOT in
     * this list. Nearly every real debit/credit SMS includes an "Avl Bal
     * Rs.X" trailer as routine information - filtering on that phrase
     * would silently reject genuine transactions, not just junk. Only
     * filter phrases that are exclusive to non-transactional messages.
     *
     * Bare "otp" is deliberately NOT in this list either, for the same
     * reason: bank transaction emails routinely include a security
     * disclaimer footer like "never share your card number/CVV/OTP with
     * anyone", which contains the substring "otp" despite being a
     * completely ordinary, legitimate transaction alert. "one time
     * password" (spelled out) is more specific and safe to keep, and
     * "do not share"/"never share" already catch real OTP messages
     * phrased the standard way ("do not share this OTP with anyone").
     */
    @Column(name = "ignore_keywords", length = 600)
    @Builder.Default
    private String ignoreKeywords = "one time password,do not share,never share,is your verification,"
            + "will expire,offer,discount,cashback offer,congratulations,you have won,pre-approved,"
            + "loan offer,apply now,statement is ready,due on,e-statement";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_category_id")
    private Category defaultCategory;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Marks the rows created by DataSeeder so they can be refreshed on upgrade. */
    @Column(name = "seeded", nullable = false)
    @Builder.Default
    private boolean seeded = false;
}
