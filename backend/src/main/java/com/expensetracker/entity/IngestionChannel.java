package com.expensetracker.entity;

/**
 * Where an automatically-imported transaction came from.
 * SMS is the primary channel (every bank sends transaction SMS);
 * EMAIL is the secondary channel (only some banks email every transaction).
 */
public enum IngestionChannel {
    SMS,
    EMAIL
}
