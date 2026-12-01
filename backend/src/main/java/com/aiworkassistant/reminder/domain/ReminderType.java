package com.aiworkassistant.reminder.domain;

public enum ReminderType {
    /** Nhắc trước hạn N phút; tự tính lại khi hạn của task đổi. */
    BEFORE_DUE,
    /** Nhắc đúng một thời điểm cố định. */
    ABSOLUTE
}
