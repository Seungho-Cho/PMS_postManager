package com.mason.portfolio.work.repository;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.work.entity.SaleStatus;

/**
 * 전체 작품 목록 필터.
 *
 * @param keyword 작품명·키트명·모델러 닉네임 부분 일치 (대소문자 무시)
 * @param genre 작품 장르에 포함
 * @param saleStatus ON(판매중) / SOLD(판매완료), null이면 전체
 * @param oldestFirst true면 오래된순, false면 최신순
 */
public record WorkSearchCondition(String keyword, Genre genre, SaleStatus saleStatus, boolean oldestFirst) {
}
