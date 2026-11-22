package com.fiwpr06.lanmonitorfx.event;

import java.time.LocalDateTime;

/**
 * Lớp cơ sở cho mọi sự kiện truyền nhận trong hệ sinh thái LanMonitorFX (Observer Pattern).
 */
public abstract class AppEvent {

    private final LocalDateTime timestamp = LocalDateTime.now();

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
