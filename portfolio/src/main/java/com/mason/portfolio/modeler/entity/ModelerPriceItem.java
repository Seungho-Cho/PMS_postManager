package com.mason.portfolio.modeler.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 작업별 시작가 한 줄. 한 모델러 안에서 작업 유형은 중복될 수 없다 (화면에서도 이미 고른 유형은 비활성).
 * 목록 카드의 '대표 시작가'는 sortOrder가 가장 앞선 항목.
 */
@Entity
@Table(
    name = "modeler_price_items",
    uniqueConstraints = @UniqueConstraint(name = "uk_modeler_price_item_type", columnNames = {"modeler_id", "work_type"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModelerPriceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modeler_id", nullable = false)
    private Modeler modeler;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_type", nullable = false, length = 30)
    private WorkType workType;

    @Enumerated(EnumType.STRING)
    @Column(name = "price_mode", nullable = false, length = 10)
    private PriceMode mode;

    /** mode가 AMOUNT일 때만 값이 있다 (원 단위) */
    @Column(name = "amount")
    private Integer amount;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    ModelerPriceItem(Modeler modeler, WorkType workType, PriceMode mode, Integer amount, int sortOrder) {
        this.modeler = modeler;
        this.workType = workType;
        this.mode = mode;
        this.amount = mode == PriceMode.AMOUNT ? amount : null;
        this.sortOrder = sortOrder;
    }

    void update(PriceMode mode, Integer amount, int sortOrder) {
        this.mode = mode;
        this.amount = mode == PriceMode.AMOUNT ? amount : null;
        this.sortOrder = sortOrder;
    }
}
