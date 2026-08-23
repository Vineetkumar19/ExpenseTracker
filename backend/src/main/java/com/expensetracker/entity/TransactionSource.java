package com.expensetracker.entity;

/**
 * How a transaction record entered the ledger. Used for cross-channel
 * de-duplication: an SMS-sourced record outranks an EMAIL-sourced one for
 * the same payment, and a MANUAL record is never overwritten automatically.
 */
public enum TransactionSource {
    MANUAL,
    SMS,
    EMAIL
}
