package com.mason.portfolio.common;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 작품/모델러 장르. 목록 필터와 칩 표시에 쓰이며, 추가하려면 재배포가 필요하다 (운영 중 추가가 잦아지면 테이블로 전환).
 */
@Getter
@RequiredArgsConstructor
public enum Genre {
    AFV("AFV"),
    AERO("Aero"),
    SHIP("Ship"),
    AUTO("Auto"),
    GUNPLA("건프라"),
    FIGURE("Figure"),
    DIORAMA("디오라마");

    private final String label;
}
