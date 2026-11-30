package com.mason.portfolio.work.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 작품 판매 상태. NONE이면 목록·상세에 판매 정보를 표시하지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum SaleStatus {
    NONE("판매 안 함"),
    ON("판매중"),
    SOLD("판매완료");

    private final String label;
}
