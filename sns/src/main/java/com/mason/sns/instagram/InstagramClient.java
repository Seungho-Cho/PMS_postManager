package com.mason.sns.instagram;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Instagram API with Instagram Login 클라이언트.
 * graph.instagram.com에 자기 정보 조회(/me)를 보내 성공 여부로 유효성을 판단한다.
 * Access Token은 DB({@link com.mason.core.config.entity.AppConfig})에 저장되어 바뀔 수 있어 호출 시점에 매번 전달받는다.
 */
@Component
public class InstagramClient {

    private static final Logger log = LoggerFactory.getLogger(InstagramClient.class);

    private static final int CONTAINER_STATUS_MAX_ATTEMPTS = 10;
    private static final long CONTAINER_STATUS_POLL_INTERVAL_MS = 2000;

    private final RestClient restClient = RestClient.create("https://graph.instagram.com/v21.0");
    private final ObjectMapper objectMapper = new ObjectMapper();

    public TokenCheckResult checkToken(String accessToken) {
        try {
            restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/me")
                    .queryParam("fields", "id,username")
                    .queryParam("access_token", accessToken)
                    .build())
                .retrieve()
                .toBodilessEntity();
            return new TokenCheckResult(true, null);
        } catch (RestClientResponseException e) {
            return new TokenCheckResult(false, extractErrorMessage(e));
        }
    }

    /**
     * 만료 전 장기 토큰만 갱신 가능하다 (이미 만료된 토큰은 OAuth 재인증부터 다시 해야 한다).
     * 앱시크릿이 필요 없고, 새 60일짜리 토큰을 발급받는다.
     */
    public RefreshTokenResult refreshToken(String accessToken) {
        try {
            RefreshTokenResponse response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/refresh_access_token")
                    .queryParam("grant_type", "ig_refresh_token")
                    .queryParam("access_token", accessToken)
                    .build())
                .retrieve()
                .body(RefreshTokenResponse.class);
            return new RefreshTokenResult(true, response.accessToken(), null);
        } catch (RestClientResponseException e) {
            return new RefreshTokenResult(false, null, extractErrorMessage(e));
        }
    }

    /**
     * 사진 1장이면 단일 이미지, 2장 이상이면 카루셀로 발행한다.
     * 컨테이너 생성 → 발행 → permalink 조회까지 한 번에 처리한다.
     */
    public PublishResult publish(String accessToken, List<String> imageUrls, String caption) {
        try {
            String creationId = imageUrls.size() == 1
                ? createImageContainer(accessToken, imageUrls.get(0), caption)
                : createCarouselContainer(accessToken, imageUrls, caption);
            log.debug("[Instagram] media container created: creationId={}", creationId);
            waitUntilContainerReady(accessToken, creationId);
            String mediaId = publishContainer(accessToken, creationId);
            log.debug("[Instagram] media published: mediaId={}", mediaId);
            String permalink = getPermalink(accessToken, mediaId);
            log.debug("[Instagram] permalink resolved: mediaId={}, permalink={}", mediaId, permalink);
            return new PublishResult(true, permalink, null, null);
        } catch (RestClientResponseException e) {
            log.warn("[Instagram] publish failed: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            return new PublishResult(false, null, extractErrorMessage(e), e.getResponseBodyAsString());
        }
    }

    private String createImageContainer(String accessToken, String imageUrl, String caption) {
        log.debug("[Instagram] creating image container: imageUrl={}", imageUrl);
        ResponseEntity<String> response = restClient.post()
            .uri(uriBuilder -> uriBuilder
                .path("/me/media")
                .queryParam("image_url", imageUrl)
                .queryParam("caption", caption)
                .queryParam("access_token", accessToken)
                .build())
            .retrieve()
            .toEntity(String.class);
        return parseAndLog("create image container", response, MediaContainerResponse.class).id();
    }

    private String createCarouselContainer(String accessToken, List<String> imageUrls, String caption) {
        List<String> childIds = imageUrls.stream()
            .map(imageUrl -> {
                String childId = createCarouselItemContainer(accessToken, imageUrl);
                waitUntilContainerReady(accessToken, childId);
                return childId;
            })
            .toList();

        ResponseEntity<String> response = restClient.post()
            .uri(uriBuilder -> uriBuilder
                .path("/me/media")
                .queryParam("media_type", "CAROUSEL")
                .queryParam("children", String.join(",", childIds))
                .queryParam("caption", caption)
                .queryParam("access_token", accessToken)
                .build())
            .retrieve()
            .toEntity(String.class);
        return parseAndLog("create carousel container", response, MediaContainerResponse.class).id();
    }

    private String createCarouselItemContainer(String accessToken, String imageUrl) {
        log.debug("[Instagram] creating carousel item container: imageUrl={}", imageUrl);
        ResponseEntity<String> response = restClient.post()
            .uri(uriBuilder -> uriBuilder
                .path("/me/media")
                .queryParam("image_url", imageUrl)
                .queryParam("is_carousel_item", "true")
                .queryParam("access_token", accessToken)
                .build())
            .retrieve()
            .toEntity(String.class);
        return parseAndLog("create carousel item container", response, MediaContainerResponse.class).id();
    }

    private String publishContainer(String accessToken, String creationId) {
        log.debug("[Instagram] publishing container: creationId={}", creationId);
        ResponseEntity<String> response = restClient.post()
            .uri(uriBuilder -> uriBuilder
                .path("/me/media_publish")
                .queryParam("creation_id", creationId)
                .queryParam("access_token", accessToken)
                .build())
            .retrieve()
            .toEntity(String.class);
        return parseAndLog("publish container", response, MediaContainerResponse.class).id();
    }

    /**
     * 미디어 컨테이너는 생성이 비동기로 처리된다.
     * status_code가 FINISHED가 될 때까지 폴링한 뒤에야 발행/카루셀 조립에 사용할 수 있다.
     */
    private void waitUntilContainerReady(String accessToken, String containerId) {
        for (int attempt = 1; attempt <= CONTAINER_STATUS_MAX_ATTEMPTS; attempt++) {
            String statusCode = getContainerStatus(accessToken, containerId);
            log.debug("[Instagram] container status: containerId={}, attempt={}, status={}", containerId, attempt, statusCode);

            if ("FINISHED".equals(statusCode)) {
                return;
            }
            if ("ERROR".equals(statusCode) || "EXPIRED".equals(statusCode)) {
                throw new IllegalStateException("Instagram 미디어 컨테이너 처리 실패 (containerId=" + containerId + ", status=" + statusCode + ")");
            }

            try {
                Thread.sleep(CONTAINER_STATUS_POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Instagram 컨테이너 상태 대기 중 인터럽트됨", e);
            }
        }
        throw new IllegalStateException("Instagram 미디어 컨테이너 처리 시간 초과 (containerId=" + containerId + ")");
    }

    private String getContainerStatus(String accessToken, String containerId) {
        ResponseEntity<String> response = restClient.get()
            .uri(uriBuilder -> uriBuilder
                .path("/{containerId}")
                .queryParam("fields", "status_code")
                .queryParam("access_token", accessToken)
                .build(containerId))
            .retrieve()
            .toEntity(String.class);
        return parseAndLog("get container status", response, ContainerStatusResponse.class).statusCode();
    }

    private String getPermalink(String accessToken, String mediaId) {
        log.debug("[Instagram] fetching permalink: mediaId={}", mediaId);
        ResponseEntity<String> response = restClient.get()
            .uri(uriBuilder -> uriBuilder
                .path("/{mediaId}")
                .queryParam("fields", "permalink")
                .queryParam("access_token", accessToken)
                .build(mediaId))
            .retrieve()
            .toEntity(String.class);
        return parseAndLog("get permalink", response, PermalinkResponse.class).permalink();
    }

    private <T> T parseAndLog(String label, ResponseEntity<String> response, Class<T> type) {
        log.debug("[Instagram] {} response: status={}, body={}", label, response.getStatusCode(), response.getBody());
        try {
            return objectMapper.readValue(response.getBody(), type);
        } catch (Exception e) {
            throw new IllegalStateException("Instagram 응답 파싱 실패 (" + label + "): " + response.getBody(), e);
        }
    }

    private String extractErrorMessage(RestClientResponseException e) {
        try {
            GraphErrorEnvelope envelope = objectMapper.readValue(e.getResponseBodyAsString(), GraphErrorEnvelope.class);
            return envelope.error().message();
        } catch (Exception parseFailure) {
            log.warn("[Instagram] failed to parse error body: {}", e.getResponseBodyAsString(), parseFailure);
            return "Instagram API 호출에 실패했습니다.";
        }
    }

    public record TokenCheckResult(boolean valid, String message) {
    }

    public record RefreshTokenResult(boolean success, String newAccessToken, String message) {
    }

    public record PublishResult(boolean success, String permalink, String message, String rawResponse) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RefreshTokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("expires_in") Long expiresIn
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MediaContainerResponse(String id) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record PermalinkResponse(String permalink) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ContainerStatusResponse(@JsonProperty("status_code") String statusCode) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GraphErrorEnvelope(GraphError error) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GraphError(String message) {
    }
}
