package com.mason.portfolio.work.entity;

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
 * 작품 사진 한 장. R2에는 리사이즈본만 저장한다 (표시용 긴 변 2048px + 목록용 썸네일 긴 변 600px, 원본은 보관하지 않음).
 * 경로: member/{memberId}/works/{uuid}.jpg, 썸네일은 같은 이름에 -thumb.
 * 디스코드/MMZ에서 가져온 사진도 서버가 내려받아 같은 방식으로 저장한다 (출처는 저장하지 않음).
 */
@Entity
@Table(name = "work_photos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_id", nullable = false)
    private Work work;

    @Column(name = "image_key", nullable = false, length = 300)
    private String imageKey;

    @Column(name = "thumb_key", nullable = false, length = 300)
    private String thumbKey;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** 대표 사진: 목록 썸네일과 작품 상세 첫 화면. 작품당 정확히 1장 (Work가 보장) */
    @Column(name = "cover", nullable = false)
    private boolean cover;

    public WorkPhoto(String imageKey, String thumbKey) {
        this.imageKey = imageKey;
        this.thumbKey = thumbKey;
    }

    void attach(Work work, int sortOrder, boolean cover) {
        this.work = work;
        this.sortOrder = sortOrder;
        this.cover = cover;
    }
}
