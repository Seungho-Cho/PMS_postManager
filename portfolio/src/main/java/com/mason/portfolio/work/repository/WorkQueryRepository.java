package com.mason.portfolio.work.repository;

import com.mason.portfolio.work.entity.Work;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface WorkQueryRepository {

    /** 전체 작품 목록: 작품·모델러 페이지 모두 공개인 작품만, 조건은 모두 선택(null이면 무시) */
    Page<Work> searchPublic(WorkSearchCondition condition, Pageable pageable);
}
