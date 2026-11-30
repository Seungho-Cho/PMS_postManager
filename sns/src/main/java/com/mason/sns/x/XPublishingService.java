package com.mason.sns.x;

import java.util.List;

import com.mason.sns.image.PhotoRenderService;
import com.mason.core.log.AppLogService;
import com.mason.core.log.entity.AppLog.LogSource;
import com.mason.sns.post.PostCaptionFormatter;
import com.mason.sns.post.PostRepository;
import com.mason.sns.post.SnsPlatform;
import com.mason.sns.post.dto.PublishOldestScheduledResponse;
import com.mason.sns.post.entity.Post;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약(SCHEDULED) 상태인 포스트 중 가장 오래된 1건을 X에 발행한다.
 * 설정 화면의 수동 버튼과 {@code PostScheduler}(자동 스케줄)가 이 메서드들을 공유한다.
 * Instagram과는 별도로 동작하며, 둘을 같이 발행하는 조합 로직은 {@code PostScheduler}에 있다.
 */
@Service
public class XPublishingService {

    private static final Logger log = LoggerFactory.getLogger(XPublishingService.class);

    private final PostRepository postRepository;
    private final XKeyService xKeyService;
    private final XClient xClient;
    private final PostCaptionFormatter postCaptionFormatter;
    private final PhotoRenderService photoRenderService;
    private final AppLogService appLogService;

    public XPublishingService(
        PostRepository postRepository,
        XKeyService xKeyService,
        XClient xClient,
        PostCaptionFormatter postCaptionFormatter,
        PhotoRenderService photoRenderService,
        AppLogService appLogService
    ) {
        this.postRepository = postRepository;
        this.xKeyService = xKeyService;
        this.xClient = xClient;
        this.postCaptionFormatter = postCaptionFormatter;
        this.photoRenderService = photoRenderService;
        this.appLogService = appLogService;
    }

    @Transactional
    public PublishOldestScheduledResponse publishOldestScheduled() {
        Post post = postRepository.findFirstByStatusOrderByCreatedAtAsc(Post.PostStatus.SCHEDULED)
            .orElse(null);
        if (post == null) {
            log.debug("[X] no SCHEDULED post to publish");
            return new PublishOldestScheduledResponse(false, null, false, "발행할 예약 포스트가 없습니다.");
        }

        return publish(post);
    }

    /**
     * 주어진 포스트를 X에 발행한다.
     */
    @Transactional
    public PublishOldestScheduledResponse publish(Post post) {
        String caption = postCaptionFormatter.format(
            SnsPlatform.X,
            post.getTitle(),
            post.getCaption(),
            post.getMakerName(),
            post.getMakerInstagramId(),
            post.getMakerXId()
        );
        List<byte[]> images = post.getPhotos().stream()
            .map(photo -> photoRenderService.render(photo.getId(), SnsPlatform.X))
            .toList();
        log.debug("[X] publishing post id={}, imageCount={}", post.getId(), images.size());

        XClient.PublishResult result;
        try {
            result = xClient.publish(xKeyService.getCredentials(), caption, images);
        } catch (RuntimeException e) {
            log.warn("[X] post id={} publish error", post.getId(), e);
            appLogService.record(LogSource.X, String.valueOf(post.getId()), e.getMessage(), e);
            post.markFailed();
            return new PublishOldestScheduledResponse(true, post.getId(), false, "X 발행 중 오류가 발생했습니다: " + e.getMessage());
        }

        if (result.success()) {
            log.info("[X] post id={} published, permalink={}", post.getId(), result.permalink());
            post.markXPosted(result.permalink());
            return new PublishOldestScheduledResponse(true, post.getId(), true, "발행 완료");
        }

        log.warn("[X] post id={} publish failed: {}", post.getId(), result.message());
        appLogService.record(LogSource.X, String.valueOf(post.getId()), result.message(), result.rawResponse());
        post.markFailed();
        return new PublishOldestScheduledResponse(true, post.getId(), false, result.message());
    }
}