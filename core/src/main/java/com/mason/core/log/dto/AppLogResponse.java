package com.mason.core.log.dto;

import java.time.LocalDateTime;

import com.mason.core.log.entity.AppLog;

public record AppLogResponse(
    AppLog.LogSource source,
    String message,
    String detail,
    LocalDateTime createdAt
) {

    public static AppLogResponse from(AppLog appLog) {
        return new AppLogResponse(appLog.getSource(), appLog.getMessage(), appLog.getDetail(), appLog.getCreatedAt());
    }
}