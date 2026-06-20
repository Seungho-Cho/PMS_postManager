package com.mason.common.event;

/**
 * api의 예약 발행 스케줄러가 Instagram/X 발행을 시도한 뒤 결과를 discord-bot에 알리는 이벤트.
 * discord-bot은 DB에 접근하지 않으므로, 관리자에게 멘션을 보낼 때 필요한 {@code adminDiscordId}도
 * api가 app_configs(discord.admin-id)에서 읽어 함께 실어 보낸다.
 *
 * @param success           Instagram/X 발행이 모두 성공했는지 여부
 * @param instagramPostUrl  성공한 경우의 Instagram 게시물 링크, 아니면 null
 * @param xPostUrl          성공한 경우의 X 게시물 링크, 아니면 null
 * @param adminDiscordId    실패 시 멘션할 관리자 디스코드 ID, 설정이 없으면 null
 */
public record PostPublished(
    String discordMessageId,
    String authorDiscordId,
    boolean success,
    String instagramPostUrl,
    String xPostUrl,
    String adminDiscordId
) {
}