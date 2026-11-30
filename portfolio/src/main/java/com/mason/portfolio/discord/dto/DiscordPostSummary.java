package com.mason.portfolio.discord.dto;

import java.time.Instant;
import java.util.List;

/**
 * 작품 채널(포럼)에 내가 쓴 글.
 *
 * @param id 글(스레드) ID. 스노우플레이크라 JS 숫자 정밀도를 넘어서 문자열
 * @param tags 포럼 태그 이름
 */
public record DiscordPostSummary(String id, String title, List<String> tags, Instant createdAt) {
}
