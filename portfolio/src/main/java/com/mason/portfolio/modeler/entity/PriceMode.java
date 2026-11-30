package com.mason.portfolio.modeler.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 작업별 시작가 표시 방식. AMOUNT만 금액을 가지고, W1~W3는 ₩ 등급(최저시급 이하 / 수준 / +기술료).
 */
@Getter
@RequiredArgsConstructor
public enum PriceMode {
    AMOUNT("금액"),
    W1("₩"),
    W2("₩₩"),
    W3("₩₩₩"),
    QUOTE("상담 후 견적");

    private final String label;
}
