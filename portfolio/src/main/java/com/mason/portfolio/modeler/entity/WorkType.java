package com.mason.portfolio.modeler.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 의뢰 작업 유형 (모델러별 작업별 시작가, 모델러 목록의 '작업 유형' 필터).
 */
@Getter
@RequiredArgsConstructor
public enum WorkType {
    BASIC_ASSEMBLY("기본조립"),
    BASIC_PAINT("기본도색"),
    FULL_FINISH("전체완성"),
    DETAIL_UP("개수 및 디테일업"),
    DIORAMA("디오라마"),
    PAINT_SERVICE("도색대행"),
    REPAIR("수리 및 복원");

    private final String label;
}
