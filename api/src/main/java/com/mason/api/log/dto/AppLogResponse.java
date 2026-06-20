package com.mason.api.log.dto;

import java.time.LocalDateTime;

import com.mason.api.log.entity.AppLog;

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