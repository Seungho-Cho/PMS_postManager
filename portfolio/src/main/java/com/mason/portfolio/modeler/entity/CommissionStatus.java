package com.mason.portfolio.modeler.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 의뢰 상태.
 */
@Getter
@RequiredArgsConstructor
public enum CommissionStatus {
    OPEN("의뢰 받는 중"),
    PAUSED("잠시 마감"),
    CLOSED("의뢰 안 받음");

    private final String label;
}
