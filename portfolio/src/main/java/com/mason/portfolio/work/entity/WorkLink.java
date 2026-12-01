package com.mason.portfolio.work.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 작품 관련 링크 한 줄 (MMZ·블로그 등 이 작품을 올린 글이나 작업기). 작품에 딸린 값이라 식별자 없이 목록째 교체한다.
 * 사이트 이름(MMZ, 네이버 블로그 등)은 저장하지 않고 화면이 주소를 보고 붙인다.
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkLink {

    @Column(name = "url", nullable = false, length = 500)
    private String url;

    /** 비어 있으면 null (화면에서 '게시글 보기'로 표시) */
    @Column(name = "title", length = 100)
    private String title;

    public WorkLink(String url, String title) {
        this.url = url;
        this.title = title;
    }
}
