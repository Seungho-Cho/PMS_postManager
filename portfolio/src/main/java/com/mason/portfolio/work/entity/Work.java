package com.mason.portfolio.work.entity;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.common.YearMonthConverter;
import com.mason.portfolio.modeler.entity.Modeler;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 작품. 다른 사람에게는 작품과 모델러 페이지가 모두 PUBLIC일 때만 보이고, 본인은 항상 볼 수 있다.
 * 사진은 1~30장, 대표 사진은 정확히 1장.
 */
@Entity
@Table(name = "works", indexes = @Index(name = "idx_works_modeler_created", columnList = "modeler_id, created_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Work {

    public static final int MAX_PHOTOS = 30;

    /** 완성 연월 최신순, 연월이 없는 작품은 맨 뒤 (같은 연월이면 등록 최신순) */
    public static final java.util.Comparator<Work> COMPLETED_DESC = java.util.Comparator
        .comparing(Work::getCompletedAt, java.util.Comparator.nullsLast(java.util.Comparator.<YearMonth>reverseOrder()))
        .thenComparing(Work::getCreatedAt, java.util.Comparator.reverseOrder());
    public static final int MAX_LINKS = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modeler_id", nullable = false)
    private Modeler modeler;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @ElementCollection
    @CollectionTable(name = "work_genres", joinColumns = @JoinColumn(name = "work_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "genre", nullable = false, length = 20)
    private Set<Genre> genres = new HashSet<>();

    /** 자유 입력 (예: 1/35, 1/144, 논스케일) */
    @Column(name = "scale", length = 30)
    private String scale;

    /** 자유 입력 (자동완성 없음) */
    @Column(name = "maker", length = 50)
    private String maker;

    @Column(name = "kit_name", length = 100)
    private String kitName;

    @Convert(converter = YearMonthConverter.class)
    @Column(name = "completed_ym", length = 7)
    private YearMonth completedAt;

    /** 자유 입력 (예: 약 3주) */
    @Column(name = "work_period", length = 50)
    private String workPeriod;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 10)
    private Visibility visibility = Visibility.PUBLIC;

    @Enumerated(EnumType.STRING)
    @Column(name = "sale_status", nullable = false, length = 10)
    private SaleStatus saleStatus = SaleStatus.NONE;

    /** 원 단위. 판매 안 함이거나 가격 비공개면 null */
    @Column(name = "sale_price")
    private Integer salePrice;

    /** 판매중/판매완료인데 금액 대신 '가격 문의'로 표시 */
    @Column(name = "price_hidden", nullable = false)
    private boolean priceHidden;

    @OneToMany(mappedBy = "work", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<WorkPhoto> photos = new ArrayList<>();

    /** 관련 링크 (입력 순서 = sort_order) */
    @ElementCollection
    @CollectionTable(name = "work_links", joinColumns = @JoinColumn(name = "work_id"))
    @OrderColumn(name = "sort_order")
    private List<WorkLink> links = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Work(Modeler modeler) {
        this.modeler = modeler;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public void updateInfo(WorkInfo info) {
        if (info.genres() == null || info.genres().isEmpty()) {
            throw new IllegalArgumentException("장르를 1개 이상 골라 주세요.");
        }
        this.title = info.title();
        this.genres.clear();
        this.genres.addAll(EnumSet.copyOf(info.genres()));
        this.scale = info.scale();
        this.maker = info.maker();
        this.kitName = info.kitName();
        this.completedAt = info.completedAt();
        this.workPeriod = info.workPeriod();
        this.description = info.description();
        this.visibility = info.visibility();
        updateSale(info.saleStatus(), info.salePrice(), info.priceHidden());
        touch();
    }

    /**
     * 판매 정보. 화면 규칙과 같게 정리한다: 판매 안 함이면 가격·비공개 플래그를 비우고, 가격 비공개면 금액을 저장하지 않는다.
     */
    private void updateSale(SaleStatus status, Integer price, boolean hidden) {
        this.saleStatus = status == null ? SaleStatus.NONE : status;
        if (this.saleStatus == SaleStatus.NONE) {
            this.salePrice = null;
            this.priceHidden = false;
            return;
        }
        this.priceHidden = hidden;
        this.salePrice = hidden ? null : price;
    }

    /**
     * 사진 전체를 화면 순서대로 교체한다. 유지되는 사진은 같은 객체를 넘기면 그대로 남고(순서·대표만 갱신),
     * 목록에서 빠진 사진은 orphanRemoval로 삭제된다. 작품당 사진은 1~30장, 대표는 정확히 1장.
     *
     * @return 목록에서 빠져 삭제되는 사진 (호출 측이 커밋 후 R2 파일 정리에 사용)
     */
    public List<WorkPhoto> replacePhotos(List<WorkPhoto> ordered, int coverIndex) {
        if (ordered.isEmpty()) {
            throw new IllegalArgumentException("사진을 1장 이상 넣어 주세요.");
        }
        if (ordered.size() > MAX_PHOTOS) {
            throw new IllegalArgumentException("사진은 최대 " + MAX_PHOTOS + "장까지 넣을 수 있어요.");
        }
        if (coverIndex < 0 || coverIndex >= ordered.size()) {
            throw new IllegalArgumentException("대표 사진을 골라 주세요.");
        }
        List<WorkPhoto> removed = new ArrayList<>(this.photos);
        removed.removeAll(ordered);

        this.photos.retainAll(ordered);
        for (int i = 0; i < ordered.size(); i++) {
            WorkPhoto photo = ordered.get(i);
            photo.attach(this, i, i == coverIndex);
            if (!this.photos.contains(photo)) {
                this.photos.add(photo);
            }
        }
        this.photos.sort((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()));
        touch();
        return removed;
    }

    /** 관련 링크 전체 교체 (화면 순서 그대로) */
    public void replaceLinks(List<WorkLink> links) {
        if (links.size() > MAX_LINKS) {
            throw new IllegalArgumentException("관련 링크는 최대 " + MAX_LINKS + "개까지 넣을 수 있어요.");
        }
        this.links.clear();
        this.links.addAll(links);
        touch();
    }

    public WorkPhoto getCoverPhoto() {
        return photos.stream().filter(WorkPhoto::isCover).findFirst().orElse(null);
    }

    public boolean isOwnedBy(Long memberId) {
        return modeler.isOwnedBy(memberId);
    }

    /** 다른 사람에게 보이는지 (작품과 모델러 페이지 모두 공개) */
    public boolean isPubliclyVisible() {
        return visibility == Visibility.PUBLIC && modeler.getVisibility() == Visibility.PUBLIC;
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
        this.modeler.touchActivity(); // 모델러 목록 '최근 업데이트순'
    }

    /** 사진을 제외한 작품 정보 (등록/수정 공용) */
    public record WorkInfo(
        String title,
        Set<Genre> genres,
        String scale,
        String maker,
        String kitName,
        YearMonth completedAt,
        String workPeriod,
        String description,
        Visibility visibility,
        SaleStatus saleStatus,
        Integer salePrice,
        boolean priceHidden
    ) {
    }
}
