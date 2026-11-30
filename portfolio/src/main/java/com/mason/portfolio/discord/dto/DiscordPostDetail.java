package com.mason.portfolio.discord.dto;

import java.util.List;

/**
 * 글의 사진 목록.
 *
 * @param photos url은 원본(작품 등록 시 서버가 내려받음, 디스코드 서명 URL이라 일정 시간 후 만료), thumbUrl은 고르기 화면용
 */
public record DiscordPostDetail(String id, String title, List<Photo> photos) {

    public record Photo(String url, String thumbUrl) {
    }
}
