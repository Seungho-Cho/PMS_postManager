package com.mason.sns.post;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import com.mason.core.config.AppConfigService;

import jakarta.persistence.EntityNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * {@code web.schedule.post.time}(HH:mm)에 설정된 시각이 지나면, 그날 처음 한 번만
 * {@link PostPublishService#publishOldestScheduledPost()}를 호출한다.
 * 설정값이 DB에 있어 재배포 없이 바뀔 수 있으므로 고정 cron이 아니라 매분 폴링한다.
 * 실제 SNS 계정에 발행되므로 {@code app.scheduler.enabled=true}(prod 프로파일)일 때만 빈으로 등록된다.
 */
@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true")
public class PostScheduler {

    private static final Logger log = LoggerFactory.getLogger(PostScheduler.class);
    private static final String SCHEDULE_TIME_CONFIG = "web.schedule.post.time";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppConfigService appConfigService;
    private final PostPublishService postPublishService;

    private LocalDate lastRunDate;

    public PostScheduler(AppConfigService appConfigService, PostPublishService postPublishService) {
        this.appConfigService = appConfigService;
        this.postPublishService = postPublishService;
    }

    @Scheduled(fixedRate = 60_000)
    public void checkAndPublish() {
        LocalDateTime now = LocalDateTime.now();
        if (lastRunDate != null && lastRunDate.equals(now.toLocalDate())) {
            return;
        }

        LocalTime scheduledTime = readScheduledTime();
        if (scheduledTime == null || now.toLocalTime().isBefore(scheduledTime)) {
            return;
        }

        lastRunDate = now.toLocalDate();
        log.info("[Scheduler] 예약 발행 시각 도달 (scheduledTime={}), 발행을 시작합니다.", scheduledTime);
        postPublishService.publishOldestScheduledPost();
    }

    private LocalTime readScheduledTime() {
        try {
            String value = appConfigService.findByKey(SCHEDULE_TIME_CONFIG).getValue();
            return LocalTime.parse(value, TIME_FORMAT);
        } catch (EntityNotFoundException e) {
            log.warn("[Scheduler] {} 설정이 없어 자동 발행을 건너뜁니다.", SCHEDULE_TIME_CONFIG);
            return null;
        } catch (DateTimeException e) {
            log.warn("[Scheduler] {} 설정값을 HH:mm 형식으로 해석할 수 없습니다: {}", SCHEDULE_TIME_CONFIG, e.getMessage());
            return null;
        }
    }
}
