package com.mason.core.log.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 외부 연동/스케줄러 등에서 발생하는 오류를 남기는 범용 에러 로그.
 * 예: Instagram/X 발행 실패 시 {@code source=POST_SCHEDULER}, {@code targetId=postId}로 기록.
 */
@Entity
@Table(name = "app_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LogSource source;

    @Column(name = "target_id")
    private String targetId;

    @Column(nullable = false)
    private String message;

    @Column(columnDefinition = "text")
    private String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public AppLog(LogSource source, String targetId, String message, String detail) {
        this.source = source;
        this.targetId = targetId;
        this.message = message;
        this.detail = detail;
        this.createdAt = LocalDateTime.now();
    }

    public enum LogSource {
        POST_SCHEDULER,
        INSTAGRAM,
        X,
        GROQ,
        DISCORD_BOT,
        SYSTEM
    }
}
