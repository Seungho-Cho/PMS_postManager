package com.mason.portfolio.modeler.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 모델러 연락처 종류. 선언 순서가 화면 표시 순서다.
 * 항목을 추가하려면 여기와 화면 정의(PF_CONTACT_DEFS)에 한 줄씩 추가하면 된다 (DB 스키마 변경 없음).
 */
@Getter
@RequiredArgsConstructor
public enum ContactType {
    /** 값은 저장하지 않고 회원(Member)의 Discord 정보를 쓴다. 행이 있으면 공개 */
    DISCORD("디스코드"),
    X("X"),
    INSTAGRAM("Instagram"),
    BLOG("블로그"),
    MMZ("MMZ"),
    EMAIL("이메일"),
    REGION("지역");

    private final String label;
}
