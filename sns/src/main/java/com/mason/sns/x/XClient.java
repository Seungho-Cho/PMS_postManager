package com.mason.sns.x;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * X(트위터) API 클라이언트. 미디어 업로드(v1.1, multipart)와 트윗 생성(v2, JSON)을 OAuth 1.0a로 서명해 호출한다.
 * 두 엔드포인트의 바디(multipart/JSON)는 OAuth 1.0a 서명 대상이 아니라서 {@link XOAuth1Signer}는 oauth_* 파라미터만 서명한다.
 */
@Component
public class XClient {

    private static final Logger log = LoggerFactory.getLogger(XClient.class);
    private static final String MEDIA_UPLOAD_URL = "https://upload.twitter.com/1.1/media/upload.json";
    private static final String TWEETS_URL = "https://api.twitter.com/2/tweets";

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final XOAuth1Signer signer;

    public XClient(XOAuth1Signer signer) {
        this.signer = signer;
    }

    /**
     * 이미지 0장 이상 + 텍스트로 트윗을 발행한다. 사진 1장이든 여러 장(최대 4장)이든 같은 흐름으로 처리된다.
     */
    public PublishResult publish(XCredentials credentials, String text, List<byte[]> images) {
        try {
            List<String> mediaIds = images.stream()
                .map(image -> uploadMedia(credentials, image))
                .toList();
            String tweetId = createTweet(credentials, text, mediaIds);
            String permalink = "https://x.com/i/web/status/" + tweetId;
            return new PublishResult(true, permalink, null, null);
        } catch (RestClientResponseException e) {
            log.warn("[X] publish failed: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            return new PublishResult(false, null, extractErrorMessage(e), e.getResponseBodyAsString());
        }
    }

    private String uploadMedia(XCredentials credentials, byte[] image) {
        String authorization = signer.buildAuthorizationHeader("POST", MEDIA_UPLOAD_URL, credentials);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("media", new ByteArrayResource(image) {
            @Override
            public String getFilename() {
                return "image.jpg";
            }
        });

        ResponseEntity<String> response = restClient.post()
            .uri(MEDIA_UPLOAD_URL)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .retrieve()
            .toEntity(String.class);

        log.debug("[X] media upload response: status={}, body={}", response.getStatusCode(), response.getBody());
        return parse(response.getBody(), MediaUploadResponse.class).mediaId();
    }

    private String createTweet(XCredentials credentials, String text, List<String> mediaIds) {
        String authorization = signer.buildAuthorizationHeader("POST", TWEETS_URL, credentials);

        TweetRequest request = mediaIds.isEmpty()
            ? new TweetRequest(text, null)
            : new TweetRequest(text, new TweetRequest.Media(mediaIds));

        ResponseEntity<String> response = restClient.post()
            .uri(TWEETS_URL)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .body(request)
            .retrieve()
            .toEntity(String.class);

        log.debug("[X] create tweet response: status={}, body={}", response.getStatusCode(), response.getBody());
        return parse(response.getBody(), TweetResponseEnvelope.class).data().id();
    }

    private <T> T parse(String body, Class<T> type) {
        try {
            return objectMapper.readValue(body, type);
        } catch (Exception e) {
            throw new IllegalStateException("X 응답 파싱 실패: " + body, e);
        }
    }

    private String extractErrorMessage(RestClientResponseException e) {
        try {
            ErrorEnvelope envelope = objectMapper.readValue(e.getResponseBodyAsString(), ErrorEnvelope.class);
            if (envelope.errors() != null && !envelope.errors().isEmpty()) {
                return envelope.errors().get(0).message();
            }
            if (envelope.detail() != null) {
                return envelope.detail();
            }
            if (envelope.title() != null) {
                return envelope.title();
            }
        } catch (Exception parseFailure) {
            log.warn("[X] failed to parse error body: {}", e.getResponseBodyAsString(), parseFailure);
        }
        return "X API 호출에 실패했습니다.";
    }

    public record PublishResult(boolean success, String permalink, String message, String rawResponse) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MediaUploadResponse(@JsonProperty("media_id_string") String mediaId) {
    }

    private record TweetRequest(String text, Media media) {
        private record Media(@JsonProperty("media_ids") List<String> mediaIds) {
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TweetResponseEnvelope(TweetData data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TweetData(String id) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ErrorEnvelope(List<ErrorDetail> errors, String title, String detail) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ErrorDetail(String message) {
    }
}