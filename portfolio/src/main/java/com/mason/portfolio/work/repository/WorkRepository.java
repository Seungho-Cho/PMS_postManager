package com.mason.portfolio.work.repository;

import java.util.Collection;
import java.util.List;

import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.work.entity.Work;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkRepository extends JpaRepository<Work, Long>, WorkQueryRepository {

    /** 모델러 상세의 작품 목록 (본인이면 비공개 포함) */
    List<Work> findByModelerIdOrderByCreatedAtDesc(Long modelerId);

    List<Work> findByModelerIdAndVisibilityOrderByCreatedAtDesc(Long modelerId, Visibility visibility);

    /** 모델러 목록 카드 썸네일: 모델러별 최신 공개 작품 (호출 측에서 모델러당 3개까지 사용) */
    List<Work> findByModelerIdInAndVisibilityOrderByCreatedAtDesc(Collection<Long> modelerIds, Visibility visibility);
}
