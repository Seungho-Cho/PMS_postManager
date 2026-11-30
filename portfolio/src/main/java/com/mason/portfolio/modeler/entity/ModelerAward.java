package com.mason.portfolio.modeler.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 모델러 수상 경력. 화면에서 입력한 순서(최근 순)를 sortOrder로 보존한다.
 */
@Entity
@Table(name = "modeler_awards")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModelerAward {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modeler_id", nullable = false)
    private Modeler modeler;

    /** 자유 입력 (예: 2025). 숫자 검증은 요청 DTO에서 */
    @Column(name = "award_year", length = 10)
    private String year;

    @Column(name = "contest", nullable = false, length = 100)
    private String contest;

    @Column(name = "prize", length = 100)
    private String prize;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    ModelerAward(Modeler modeler, String year, String contest, String prize, int sortOrder) {
        this.modeler = modeler;
        this.year = year;
        this.contest = contest;
        this.prize = prize;
        this.sortOrder = sortOrder;
    }
}
