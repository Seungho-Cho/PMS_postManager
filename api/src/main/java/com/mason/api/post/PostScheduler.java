package com.mason.api.post;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import com.mason.api.config.AppConfigService;
import com.mason.api.instagram.InstagramPublishingService;
import com.mason.api.instagram.dto.InstagramStatusResponse;
import com.mason.api.log.AppLogService;
import com.mason.api.log.entity.AppLog.LogSource;
import com.mason.api.post.dto.PublishOldestScheduledResponse;
import com.mason.api.post.entity.Post;
import com.mason.api.x.XPublishingService;
import com.mason.common.event.KafkaTopics;
import com.mason.common.event.PostPublished;

import jakarta.persistence.EntityNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code web.schedule.post.time}(HH:mm)에 설정된 시각이 지나면, 그날 처음 한 번만
 * 예약(SCHEDULED) 상태 포스트 중 가장 오래된 1건을 Instagram/X에 함께 발행한다.
 * 설정값이 DB에 있어 재배포 없이 바뀔 수 있으므로 고정 cron이 아니라 매분 폴링한다.
 */
@Component
public class PostScheduler {

    private static final Logger log = LoggerFactory.getLogger(PostScheduler.class);
    private static final String SCHEDULE_TIME_CONFIG = "web.schedule.post.time";
    private static final String ADMIN_DISCORD_ID_CONFIG = "discord.admin-id";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppConfigService appConfigService;
    private final PostRepository postRepository;
    private final InstagramPublishingService instagramPublishingService;
    private final XPublishingService xPublishingService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AppLogService appLogService;

    private LocalDate lastRunDate;

    public PostScheduler(
        AppConfigService appConfigService,
        PostRepository postRepository,
        InstagramPublishingService instagramPublishingService,
        XPublishingService xPublishingService,
        KafkaTemplate<String, Object> kafkaTemplate,
        AppLogService appLogService
    ) {
        this.appConfigService = appConfigService;
        this.postRepository = postRepository;
        this.instagramPublishingService = instagramPublishingService;
        this.xPublishingService = xPublishingService;
        this.kafkaTemplate = kafkaTemplate;
        this.appLogService = appLogService;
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
        publishOldestScheduledPost();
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

    /**
     * 설정 화면의 "스케줄 강제 실행" 버튼에서도 호출된다 — 오늘 이미 자동 실행됐었는지는 따지지 않는다.
     */
    @Transactional
    public PublishOldestScheduledResponse publishOldestScheduledPost() {
        InstagramStatusResponse instagramStatus = instagramPublishingService.ensureTokenFresh();
        if (!instagramStatus.valid()) {
            log.warn("[Scheduler] Instagram 토큰이 유효하지 않습니다: {}", instagramStatus.message());
            appLogService.record(LogSource.INSTAGRAM, null, instagramStatus.message(), (String) null);
        }

        Post post = postRepository.findFirstByStatusOrderByCreatedAtAsc(Post.PostStatus.SCHEDULED)
            .orElse(null);
        if (post == null) {
            log.debug("[Scheduler] 발행할 예약 포스트가 없습니다.");
            return new PublishOldestScheduledResponse(false, null, false, "발행할 예약 포스트가 없습니다.");
        }

        boolean instagramOk = instagramStatus.valid() && instagramPublishingService.publish(post).success();
        boolean xOk = xPublishingService.publish(post).success();
        boolean success = instagramOk && xOk;

        if (!success) {
            post.markFailed();
            appLogService.record(LogSource.POST_SCHEDULER, String.valueOf(post.getId()),
                "예약 발행 실패 (instagram=%s, x=%s)".formatted(instagramOk, xOk), (String) null);
        }
        log.info("[Scheduler] post id={} 발행 결과 instagram={}, x={}", post.getId(), instagramOk, xOk);

        kafkaTemplate.send(KafkaTopics.POST_PUBLISHED, new PostPublished(
            post.getDiscordMessageId(),
            post.getAuthorDiscordId(),
            success,
            post.getInstagramPostUrl(),
            post.getXPostUrl(),
            readAdminDiscordId()
        ));

        String message = "Instagram: %s, X: %s".formatted(instagramOk ? "성공" : "실패", xOk ? "성공" : "실패");
        return new PublishOldestScheduledResponse(true, post.getId(), success, message);
    }

    private String readAdminDiscordId() {
        try {
            return appConfigService.findByKey(ADMIN_DISCORD_ID_CONFIG).getValue();
        } catch (EntityNotFoundException e) {
            log.warn("[Scheduler] {} 설정이 없어 실패 알림에 관리자 멘션을 포함하지 못합니다.", ADMIN_DISCORD_ID_CONFIG);
            return null;
        }
    }
}
