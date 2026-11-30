package com.mason.portfolio.common;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 모델러 페이지/작품 공개 여부. 모델러 페이지가 PRIVATE면 작품이 PUBLIC이어도 다른 사람에게 보이지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum Visibility {
    PUBLIC("공개"),
    PRIVATE("비공개");

    private final String label;
}
