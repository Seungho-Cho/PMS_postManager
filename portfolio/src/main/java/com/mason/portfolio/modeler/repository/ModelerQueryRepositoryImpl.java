package com.mason.portfolio.modeler.repository;

import static com.mason.portfolio.modeler.entity.QModeler.modeler;
import static com.mason.portfolio.modeler.entity.QModelerPriceItem.modelerPriceItem;

import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.Modeler;
import com.mason.portfolio.modeler.entity.WorkType;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;

/**
 * 모델러 목록 동적 검색. Spring Data가 ModelerRepository에 Impl 접미사 규칙으로 합쳐 준다.
 */
class ModelerQueryRepositoryImpl implements ModelerQueryRepository {

    private final JPAQueryFactory queryFactory;

    ModelerQueryRepositoryImpl(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    @Override
    public List<Modeler> searchPublic(ModelerSearchCondition condition) {
        return queryFactory
            .selectFrom(modeler)
            .where(
                modeler.visibility.eq(Visibility.PUBLIC),
                nicknameContains(condition.keyword()),
                hasGenre(condition.genre()),
                offersWorkType(condition.workType()),
                statusEq(condition.status())
            )
            .orderBy(modeler.lastActivityAt.desc())
            .fetch();
    }

    // where()는 null 조건을 무시하므로, 값이 없으면 null을 돌려 조건에서 빠지게 한다

    private BooleanExpression nicknameContains(String keyword) {
        return keyword == null || keyword.isBlank() ? null : modeler.nickname.containsIgnoreCase(keyword.trim());
    }

    private BooleanExpression hasGenre(Genre genre) {
        return genre == null ? null : modeler.genres.contains(genre);
    }

    private BooleanExpression offersWorkType(WorkType workType) {
        return workType == null ? null : JPAExpressions.selectOne()
            .from(modelerPriceItem)
            .where(modelerPriceItem.modeler.eq(modeler), modelerPriceItem.workType.eq(workType))
            .exists();
    }

    private BooleanExpression statusEq(CommissionStatus status) {
        return status == null ? null : modeler.commissionStatus.eq(status);
    }
}
