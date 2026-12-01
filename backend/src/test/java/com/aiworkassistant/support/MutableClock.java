package com.aiworkassistant.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Đồng hồ dùng trong integration test: mặc định chạy theo giờ thật; test có thể cố định thời điểm
 * ({@link #fixAt}) để kết quả không phụ thuộc giờ chạy (ví dụ gần nửa đêm), rồi {@link #reset()}.
 */
public class MutableClock extends Clock {

    private volatile Instant fixed;

    public void fixAt(Instant instant) {
        this.fixed = instant;
    }

    public void reset() {
        this.fixed = null;
    }

    @Override
    public Instant instant() {
        Instant value = fixed;
        return value != null ? value : Instant.now();
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
