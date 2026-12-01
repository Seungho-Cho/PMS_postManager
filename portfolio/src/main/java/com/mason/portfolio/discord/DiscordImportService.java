package com.mason.portfolio.discord;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.mason.core.config.AppConfigService;
import com.mason.core.member.entity.Member;
import com.mason.core.member.MemberService;
import com.mason.portfolio.discord.DiscordForumClient.Attachment;
import com.mason.portfolio.discord.DiscordForumClient.Channel;
import com.mason.portfolio.discord.DiscordForumClient.Tag;
import com.mason.portfolio.discord.dto.DiscordPostDetail;
import com.mason.portfolio.discord.dto.DiscordPostSummary;

import jakarta.persistence.EntityNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/**
 * 작품 사진 디스코드에서 가져오기: 작품 포럼 채널(discord.work-channel-id)에서 로그인 회원이 쓴 글과 그 글의 사진을 조회한다.
 * 사진 저장은 하지 않는다 — 화면이 고른 사진의 원본 URL을 작품 등록 요청에 실어 보내면 WorkPhotoStorage가 내려받는다.
 */
@Service
public class DiscordImportService {

    private static final Logger log = LoggerFactory.getLogger(DiscordImportService.class);

    private static final String BOT_TOKEN_KEY = "discord.bot.token";
    private static final String WORK_CHANNEL_KEY = "discord.work-channel-id";
    /** Discord 스노우플레이크 ID 기준 시각 (2015-01-01T00:00:00Z) */
    private static final long DISCORD_EPOCH_MILLIS = 1420070400000L;

    private final DiscordForumClient client;
    private final AppConfigService appConfigService;
    private final MemberService memberService;

    public DiscordImportService(DiscordForumClient client, AppConfigService appConfigService, MemberService memberService) {
        this.client = client;
        this.appConfigService = appConfigService;
        this.memberService = memberService;
    }

    /** 내가 쓴 글, 최신순 */
    public List<DiscordPostSummary> listMyPosts(Long memberId) {
        String token = config(BOT_TOKEN_KEY);
        String forumId = config(WORK_CHANNEL_KEY);
        String discordUserId = discordUserId(memberId);

        return callDiscord(() -> {
            Channel forum = client.getChannel(token, forumId);
            Map<String, String> tagNames = forum.availableTags() == null ? Map.of()
                : forum.availableTags().stream().collect(Collectors.toMap(Tag::id, Tag::name));
            return client.listForumThreads(token, forum.guildId(), forumId).stream()
                .filter(t -> discordUserId.equals(t.ownerId()))
                .sorted(Comparator.comparing((Channel t) -> Long.parseLong(t.id())).reversed())
                .map(t -> new DiscordPostSummary(
                    t.id(),
                    t.name(),
                    t.appliedTags() == null ? List.of()
                        : t.appliedTags().stream().map(tagNames::get).filter(Objects::nonNull).toList(),
                    createdAt(t.id())))
                .toList();
        });
    }

    /** 글의 사진: 글쓴이가 그 글에 올린 이미지 첨부, 올린 순서대로. 남의 글이거나 작품 채널 글이 아니면 404 */
    public DiscordPostDetail getMyPost(Long memberId, String threadId) {
        if (!threadId.matches("\\d{1,20}")) {
            throw new EntityNotFoundException("디스코드 글을 찾을 수 없어요.");
        }
        String token = config(BOT_TOKEN_KEY);
        String forumId = config(WORK_CHANNEL_KEY);
        String discordUserId = discordUserId(memberId);

        return callDiscord(() -> {
            Channel thread;
            try {
                thread = client.getChannel(token, threadId);
            } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Forbidden e) {
                thread = null;
            }
            if (thread == null || !forumId.equals(thread.parentId()) || !discordUserId.equals(thread.ownerId())) {
                throw new EntityNotFoundException("#작업/완성사진에 내가 쓴 글만 가져올 수 있어요.");
            }
            List<DiscordPostDetail.Photo> photos = client.listMessages(token, threadId).reversed().stream()
                .filter(m -> m.author() != null && discordUserId.equals(m.author().id()) && m.attachments() != null)
                .flatMap(m -> m.attachments().stream())
                .filter(a -> a.contentType() != null && a.contentType().startsWith("image/"))
                .map(a -> new DiscordPostDetail.Photo(a.url(), thumbUrl(a)))
                .toList();
            return new DiscordPostDetail(thread.id(), thread.name(), photos);
        });
    }

    private String config(String key) {
        return appConfigService.findValue(key)
            .filter(v -> !v.isBlank())
            .orElseThrow(() -> new IllegalArgumentException("디스코드 가져오기가 아직 설정되지 않았어요. 운영진에게 문의해 주세요."));
    }

    private String discordUserId(Long memberId) {
        return memberService.findById(memberId).map(Member::getDiscordUserId)
            .orElseThrow(() -> new EntityNotFoundException("회원 정보를 찾을 수 없어요."));
    }

    /** Discord 호출 실패(토큰 오류, 봇 권한 없음 등)는 사용자에게 보여줄 메시지로 바꾼다 */
    private <T> T callDiscord(Supplier<T> call) {
        try {
            return call.get();
        } catch (RestClientException e) {
            log.warn("디스코드 작품 채널 조회 실패", e);
            throw new IllegalArgumentException("디스코드에서 글을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
    }

    private static Instant createdAt(String snowflake) {
        return Instant.ofEpochMilli((Long.parseLong(snowflake) >> 22) + DISCORD_EPOCH_MILLIS);
    }

    /** 고르기 화면용 작은 미리보기: 디스코드 미디어 프록시의 리사이즈 */
    private static String thumbUrl(Attachment a) {
        String base = a.proxyUrl() != null ? a.proxyUrl() : a.url();
        return base + (base.contains("?") ? "&" : "?") + "width=400";
    }
}
