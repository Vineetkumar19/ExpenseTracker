package com.expensetracker.entity;

public enum ProcessStatus {
    /** A new transaction was created from this message. */
    CREATED,
    /** An existing EMAIL-sourced transaction was upgraded in place by a better SMS match. */
    UPGRADED,
    /** A transaction for this payment already existed - nothing was created. */
    DUPLICATE,
    /** No active rule matched the sender. */
    NO_RULE_MATCH,
    /** A rule matched, but no amount could be extracted from the body. */
    NO_AMOUNT,
    /** Matched a rule but the text looks non-transactional (OTP, promo, balance summary). */
    NOT_A_TRANSACTION,
    /** Something went wrong while processing this message. */
    ERROR
}
