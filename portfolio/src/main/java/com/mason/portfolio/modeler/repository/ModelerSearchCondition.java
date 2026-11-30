package com.mason.portfolio.modeler.repository;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.WorkType;

/**
 * 모델러 목록 필터. 각 값이 null이면 해당 조건을 적용하지 않는다.
 *
 * @param keyword 닉네임 또는 공개 연락처 값 부분 일치 (대소문자 무시)
 * @param genre 모델러 장르에 포함
 * @param workType 해당 작업 유형의 시작가를 등록한 모델러
 * @param status 의뢰 상태
 */
public record ModelerSearchCondition(String keyword, Genre genre, WorkType workType, CommissionStatus status) {
}
