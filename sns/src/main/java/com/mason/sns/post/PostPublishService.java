package com.mason.sns.post;

import com.mason.core.config.AppConfigService;
import com.mason.sns.instagram.InstagramPublishingService;
import com.mason.sns.instagram.dto.InstagramStatusResponse;
import com.mason.core.log.AppLogService;
import com.mason.core.log.entity.AppLog.LogSource;
import com.mason.sns.post.dto.PublishOldestScheduledResponse;
import com.mason.sns.post.entity.Post;
import com.mason.sns.x.XPublishingService;
import com.mason.common.event.KafkaTopics;
import com.mason.common.event.PostPublished;

import jakarta.persistence.EntityNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스케줄러(자동)와 강제실행(수동) 양쪽에서 공통으로 사용하는 발행 로직.
 * 별도 빈으로 분리해 두 경로 모두 Spring 프록시를 통해 @Transactional이 적용된다.
 */
@Service
public class PostPublishService {

    private static final Logger log = LoggerFactory.getLogger(PostPublishService.class);
    private static final String ADMIN_DISCORD_ID_CONFIG = "discord.admin-id";

    private final PostRepository postRepository;
    private final InstagramPublishingService instagramPublishingService;
    private final XPublishingService xPublishingService;
    private final AppConfigService appConfigService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AppLogService appLogService;

    public PostPublishService(
        PostRepository postRepository,
        InstagramPublishingService instagramPublishingService,
        XPublishingService xPublishingService,
        AppConfigService appConfigService,
        KafkaTemplate<String, Object> kafkaTemplate,
        AppLogService appLogService
    ) {
        this.postRepository = postRepository;
        this.instagramPublishingService = instagramPublishingService;
        this.xPublishingService = xPublishingService;
        this.appConfigService = appConfigService;
        this.kafkaTemplate = kafkaTemplate;
        this.appLogService = appLogService;
    }

    /**
     * 스케줄러와 강제실행 버튼이 공통으로 호출한다.
     * 오늘 이미 자동 실행됐는지 여부는 호출자({@link PostScheduler})가 판단한다.
     */
    @Transactional
    public PublishOldestScheduledResponse publishOldestScheduledPost() {
        InstagramStatusResponse instagramStatus = instagramPublishingService.ensureTokenFresh();
        if (!instagramStatus.valid()) {
            log.warn("[Publish] Instagram 토큰이 유효하지 않습니다: {}", instagramStatus.message());
            appLogService.record(LogSource.INSTAGRAM, null, instagramStatus.message(), (String) null);
        }

        Post post = postRepository.findFirstByStatusOrderByCreatedAtAsc(Post.PostStatus.SCHEDULED)
            .orElse(null);
        if (post == null) {
            log.debug("[Publish] 발행할 예약 포스트가 없습니다.");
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
        log.info("[Publish] post id={} 발행 결과 instagram={}, x={}", post.getId(), instagramOk, xOk);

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
            log.warn("[Publish] {} 설정이 없어 실패 알림에 관리자 멘션을 포함하지 못합니다.", ADMIN_DISCORD_ID_CONFIG);
            return null;
        }
    }
}
