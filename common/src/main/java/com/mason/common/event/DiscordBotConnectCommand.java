package com.mason.common.event;

/**
 * api가 discord-bot에게 시작/종료/재시작을 지시하는 커맨드.
 * action이 {@link DiscordBotAction#STOP}이면 botToken/watchChannelId/guideLinksJson은 사용하지 않는다(null 허용).
 * guideLinksJson은 `/메이슨` 안내 링크 목록(JSON 배열 문자열, 예: [{"label":"..","url":"..","description":".."}]).
 * 설정이 없으면 null.
 */
public record DiscordBotConnectCommand(
    DiscordBotAction action,
    String botToken,
    String watchChannelId,
    String guideLinksJson
) {
}
