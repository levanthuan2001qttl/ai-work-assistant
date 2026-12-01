package com.aiworkassistant.reminder.domain;

/** Vòng đời: PENDING → PROCESSING → SENT | FAILED | PENDING (thử lại, hoãn); PENDING → CANCELLED. */
public enum ReminderStatus {
    PENDING,
    PROCESSING,
    SENT,
    FAILED,
    CANCELLED
}
