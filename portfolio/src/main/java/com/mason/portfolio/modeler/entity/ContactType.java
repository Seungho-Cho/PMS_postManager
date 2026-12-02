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
    /** 등록 화면이 회원의 Discord 계정명을 기본값으로 채운다. 값이 없던 예전 행은 응답 시 계정명으로 대체 */
    DISCORD("디스코드"),
    X("X"),
    INSTAGRAM("Instagram"),
    BLOG("블로그"),
    MMZ("MMZ"),
    EMAIL("이메일"),
    REGION("지역");

    private final String label;
}
