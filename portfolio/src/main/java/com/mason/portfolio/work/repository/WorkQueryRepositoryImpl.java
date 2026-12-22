package com.mason.portfolio.work.repository;

import static com.mason.portfolio.modeler.entity.QModeler.modeler;
import static com.mason.portfolio.work.entity.QWork.work;

import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.work.entity.SaleStatus;
import com.mason.portfolio.work.entity.Work;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class WorkQueryRepositoryImpl implements WorkQueryRepository {

    private final JPAQueryFactory queryFactory;

    WorkQueryRepositoryImpl(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    @Override
    public Page<Work> searchPublic(WorkSearchCondition condition, Pageable pageable) {
        BooleanExpression[] where = {
            work.visibility.eq(Visibility.PUBLIC),
            modeler.visibility.eq(Visibility.PUBLIC),
            keywordMatches(condition.keyword()),
            hasGenre(condition.genre()),
            saleStatusEq(condition.saleStatus()),
        };

        List<Work> content = queryFactory
            .selectFrom(work)
            .join(work.modeler, modeler).fetchJoin() // 카드에 모델러 닉네임 표시
            .where(where)
            // 완성 연월 기준, 연월이 없는 작품은 정렬 방향과 무관하게 맨 뒤. 같은 연월이면 등록 시각 → id로 순서 고정 (페이지 간 중복·누락 방지)
            .orderBy(condition.oldestFirst() ? work.completedAt.asc().nullsLast() : work.completedAt.desc().nullsLast(),
                condition.oldestFirst() ? work.createdAt.asc() : work.createdAt.desc(),
                condition.oldestFirst() ? work.id.asc() : work.id.desc())
            .offset(pageable.getOffset())
            .limit(pageable.getPageSize())
            .fetch();

        Long total = queryFactory
            .select(work.count())
            .from(work)
            .join(work.modeler, modeler)
            .where(where)
            .fetchOne();

        return new PageImpl<>(content, pageable, total == null ? 0 : total);
    }

    private BooleanExpression keywordMatches(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String k = keyword.trim();
        return work.title.containsIgnoreCase(k)
            .or(work.kitName.containsIgnoreCase(k))
            .or(modeler.nickname.containsIgnoreCase(k));
    }

    private BooleanExpression hasGenre(Genre genre) {
        return genre == null ? null : work.genres.contains(genre);
    }

    private BooleanExpression saleStatusEq(SaleStatus status) {
        return status == null || status == SaleStatus.NONE ? null : work.saleStatus.eq(status);
    }
}
