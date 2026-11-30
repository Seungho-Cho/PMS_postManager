package com.mason.portfolio.modeler.repository;

import java.util.List;

import com.mason.portfolio.modeler.entity.Modeler;

public interface ModelerQueryRepository {

    /** 모델러 목록: 공개 모델러만, 조건은 모두 선택(null이면 무시), 최근 업데이트순 */
    List<Modeler> searchPublic(ModelerSearchCondition condition);
}
