package com.mason.portfolio.discord;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Discord REST API로 포럼 채널의 글(스레드)과 메시지를 읽는다. 인증은 봇 토큰(Bot).
 * 봇 프로세스(JDA)를 거치지 않고 web이 직접 호출 — 요청-응답 조회라 Kafka 왕복이 필요 없고, 봇 토큰은 원래 web DB에 있다.
 */
@Component
public class DiscordForumClient {

    private static final String BASE_URL = "https://discord.com/api/v10";
    /** 보관된 글 조회 페이지 수 상한 (페이지당 100개) */
    private static final int MAX_ARCHIVED_PAGES = 10;

    private final RestClient restClient = RestClient.builder().baseUrl(BASE_URL).build();

    public Channel getChannel(String token, String channelId) {
        return restClient.get().uri("/channels/{id}", channelId)
            .header("Authorization", "Bot " + token)
            .retrieve()
            .body(Channel.class);
    }

    /** 포럼의 모든 글: 활성 글(길드 단위 조회 후 부모 채널로 거름) + 보관된 글(페이지 순회) */
    public List<Channel> listForumThreads(String token, String guildId, String forumId) {
        List<Channel> threads = new ArrayList<>();
        ThreadList active = restClient.get().uri("/guilds/{id}/threads/active", guildId)
            .header("Authorization", "Bot " + token)
            .retrieve()
            .body(ThreadList.class);
        if (active != null && active.threads() != null) {
            active.threads().stream().filter(t -> forumId.equals(t.parentId())).forEach(threads::add);
        }

        String before = null;
        for (int page = 0; page < MAX_ARCHIVED_PAGES; page++) {
            String cursor = before;
            ThreadList archived = restClient.get()
                .uri(b -> {
                    b.path("/channels/{id}/threads/archived/public").queryParam("limit", 100);
                    if (cursor == null) {
                        return b.build(forumId);
                    }
                    // 타임스탬프의 '+'는 쿼리에 그대로 넣으면 인코딩되지 않아 Discord가 공백으로 읽음 → URI 변수로 넘겨 %2B로 인코딩
                    return b.queryParam("before", "{before}").build(forumId, cursor);
                })
                .header("Authorization", "Bot " + token)
                .retrieve()
                .body(ThreadList.class);
            if (archived == null || archived.threads() == null || archived.threads().isEmpty()) {
                break;
            }
            threads.addAll(archived.threads());
            if (!archived.hasMore()) {
                break;
            }
            before = archived.threads().getLast().threadMetadata().archiveTimestamp();
        }
        return threads;
    }

    /** 글의 메시지 최신순 최대 100개 */
    public List<Message> listMessages(String token, String threadId) {
        List<Message> messages = restClient.get().uri("/channels/{id}/messages?limit=100", threadId)
            .header("Authorization", "Bot " + token)
            .retrieve()
            .body(new ParameterizedTypeReference<List<Message>>() {});
        return messages == null ? List.of() : messages;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Channel(
        String id,
        String name,
        @JsonProperty("guild_id") String guildId,
        @JsonProperty("parent_id") String parentId,
        @JsonProperty("owner_id") String ownerId,
        @JsonProperty("applied_tags") List<String> appliedTags,
        @JsonProperty("available_tags") List<Tag> availableTags,
        @JsonProperty("thread_metadata") ThreadMetadata threadMetadata
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Tag(String id, String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ThreadMetadata(@JsonProperty("archive_timestamp") String archiveTimestamp) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ThreadList(List<Channel> threads, @JsonProperty("has_more") boolean hasMore) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(String id, Author author, List<Attachment> attachments) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Author(String id) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Attachment(
        String url,
        @JsonProperty("proxy_url") String proxyUrl,
        @JsonProperty("content_type") String contentType
    ) {
    }
}
