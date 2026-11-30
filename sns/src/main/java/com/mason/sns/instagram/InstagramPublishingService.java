package com.mason.sns.instagram;

import java.time.LocalDateTime;
import java.util.List;

import com.mason.sns.instagram.dto.InstagramStatusResponse;
import com.mason.core.log.AppLogService;
import com.mason.core.log.entity.AppLog.LogSource;
import com.mason.sns.post.PostCaptionFormatter;
import com.mason.sns.post.PostRepository;
import com.mason.sns.post.SnsPlatform;
import com.mason.sns.post.dto.PublishOldestScheduledResponse;
import com.mason.sns.post.entity.Post;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약(SCHEDULED) 상태인 포스트 중 가장 오래된 1건을 Instagram에 발행한다.
 * 설정 화면의 수동 버튼과 {@code PostScheduler}(자동 스케줄)가 이 메서드들을 공유한다.
 */
@Service
public class InstagramPublishingService {

    private static final Logger log = LoggerFactory.getLogger(InstagramPublishingService.class);

    private final PostRepository postRepository;
    private final InstagramKeyService instagramKeyService;
    private final InstagramClient instagramClient;
    private final PostCaptionFormatter postCaptionFormatter;
    private final AppLogService appLogService;
    private final String baseUrl;

    public InstagramPublishingService(
        PostRepository postRepository,
        InstagramKeyService instagramKeyService,
        InstagramClient instagramClient,
        PostCaptionFormatter postCaptionFormatter,
        AppLogService appLogService,
        @Value("${app.base-url}") String baseUrl
    ) {
        this.postRepository = postRepository;
        this.instagramKeyService = instagramKeyService;
        this.instagramClient = instagramClient;
        this.postCaptionFormatter = postCaptionFormatter;
        this.appLogService = appLogService;
        this.baseUrl = baseUrl;
    }

    /**
     * 토큰 유효성을 확인하고, 만료 임박이면 갱신한다. 발행할 포스트가 없어도 호출되어야 하는 점검이라 별도로 뽑아둔다.
     */
    public InstagramStatusResponse ensureTokenFresh() {
        InstagramStatusResponse status = instagramKeyService.checkStatus();
        if (status.valid() && status.estimatedExpiresAt().isBefore(LocalDateTime.now().plusDays(10))) {
            log.debug("[Instagram] token expiring soon (estimatedExpiresAt={}), refreshing", status.estimatedExpiresAt());
            instagramKeyService.refresh();
        }
        return status;
    }

    @Transactional
    public PublishOldestScheduledResponse publishOldestScheduled() {
        InstagramStatusResponse status = ensureTokenFresh();
        if (!status.valid()) {
            log.warn("[Instagram] token invalid, abort publish: {}", status.message());
            return new PublishOldestScheduledResponse(false, null, false, "Instagram 토큰이 유효하지 않습니다: " + status.message());
        }

        Post post = postRepository.findFirstByStatusOrderByCreatedAtAsc(Post.PostStatus.SCHEDULED)
            .orElse(null);
        if (post == null) {
            log.debug("[Instagram] no SCHEDULED post to publish");
            return new PublishOldestScheduledResponse(false, null, false, "발행할 예약 포스트가 없습니다.");
        }

        return publish(post);
    }

    /**
     * 주어진 포스트를 Instagram에 발행한다. 토큰은 이미 유효하다고 가정한다(호출 전 {@link #ensureTokenFresh()} 확인 필요).
     */
    @Transactional
    public PublishOldestScheduledResponse publish(Post post) {
        String caption = postCaptionFormatter.format(
            SnsPlatform.INSTAGRAM,
            post.getTitle(),
            post.getCaption(),
            post.getMakerName(),
            post.getMakerInstagramId(),
            post.getMakerXId()
        );
        String accessToken = instagramKeyService.getAccessToken();
        List<String> imageUrls = post.getPhotos().stream()
            .map(photo -> baseUrl + "/image/photos/" + photo.getId() + "?platform=INSTAGRAM")
            .toList();
        log.debug("[Instagram] publishing post id={}, imageUrls={}", post.getId(), imageUrls);

        InstagramClient.PublishResult result;
        try {
            result = instagramClient.publish(accessToken, imageUrls, caption);
        } catch (RuntimeException e) {
            log.warn("[Instagram] post id={} publish error", post.getId(), e);
            appLogService.record(LogSource.INSTAGRAM, String.valueOf(post.getId()), e.getMessage(), e);
            post.markFailed();
            return new PublishOldestScheduledResponse(true, post.getId(), false, "Instagram 발행 중 오류가 발생했습니다: " + e.getMessage());
        }

        if (result.success()) {
            log.info("[Instagram] post id={} published, permalink={}", post.getId(), result.permalink());
            post.markInstagramPosted(result.permalink());
            return new PublishOldestScheduledResponse(true, post.getId(), true, "발행 완료");
        }

        log.warn("[Instagram] post id={} publish failed: {}", post.getId(), result.message());
        appLogService.record(LogSource.INSTAGRAM, String.valueOf(post.getId()), result.message(), result.rawResponse());
        post.markFailed();
        return new PublishOldestScheduledResponse(true, post.getId(), false, result.message());
    }
}