package com.mason.portfolio.modeler.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 모델러(회원 포트폴리오 프로필). 회원 1명당 최대 1개, 사용자가 '내 모델러 정보 등록'으로 직접 만든다.
 * 회원은 다른 모듈(core)이라 엔티티 연관 대신 memberId로만 참조한다.
 * 작품이 0개여도 공개(PUBLIC)면 목록에 노출된다.
 */
@Entity
@Table(name = "modelers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Modeler {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, unique = true)
    private Long memberId;

    @Column(name = "nickname", nullable = false, length = 30)
    private String nickname;

    /** R2 객체 키. 없으면 화면에서 닉네임 첫 글자 */
    @Column(name = "avatar_key", length = 300)
    private String avatarKey;

    @Column(name = "bio", columnDefinition = "text")
    private String bio;

    @ElementCollection
    @CollectionTable(name = "modeler_genres", joinColumns = @JoinColumn(name = "modeler_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "genre", nullable = false, length = 20)
    private Set<Genre> genres = new HashSet<>();

    @OneToMany(mappedBy = "modeler", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<ModelerAward> awards = new ArrayList<>();

    /** 공개한 연락처만 행으로 존재 (표시 순서는 ContactType 선언 순서) */
    @OneToMany(mappedBy = "modeler", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ModelerContact> contacts = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "commission_status", nullable = false, length = 10)
    private CommissionStatus commissionStatus = CommissionStatus.OPEN;

    /** false면 시작가 대신 '가격 문의'로 표시 */
    @Column(name = "price_visible", nullable = false)
    private boolean priceVisible = true;

    @OneToMany(mappedBy = "modeler", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<ModelerPriceItem> priceItems = new ArrayList<>();

    /** 시작가가 마지막으로 바뀐 날 (화면의 'YYYY.MM.DD 갱신') */
    @Column(name = "price_updated_at")
    private LocalDate priceUpdatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 10)
    private Visibility visibility = Visibility.PUBLIC;

    /** 목록 '최근 업데이트순' 정렬 기준: 정보 수정·작품 등록/수정 시 갱신 */
    @Column(name = "last_activity_at", nullable = false)
    private LocalDateTime lastActivityAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Modeler(Long memberId, String nickname) {
        this.memberId = memberId;
        this.nickname = nickname;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
        this.lastActivityAt = this.createdAt;
    }

    public void updateBasic(String nickname, String bio, Set<Genre> genres, Visibility visibility) {
        this.nickname = nickname;
        this.bio = bio;
        this.genres.clear();
        if (genres != null && !genres.isEmpty()) {
            this.genres.addAll(EnumSet.copyOf(genres));
        }
        this.visibility = visibility;
        touch();
    }

    /**
     * 공개 연락처 교체. 맵에 있는 종류만 공개(행 존재)로 남는다. 값이 비어 있으면 비공개로 취급(DISCORD 제외).
     * (modeler, contact_type) unique라 시작가와 같은 이유로 같은 종류는 제자리 수정한다.
     */
    public void replaceContacts(Map<ContactType, String> values) {
        Map<ContactType, String> next = new EnumMap<>(ContactType.class);
        values.forEach((type, value) -> {
            String trimmed = value == null ? null : value.trim();
            if (type == ContactType.DISCORD || (trimmed != null && !trimmed.isEmpty())) {
                next.put(type, trimmed);
            }
        });

        this.contacts.removeIf(c -> !next.containsKey(c.getType()));
        Map<ContactType, ModelerContact> existing = this.contacts.stream()
            .collect(Collectors.toMap(ModelerContact::getType, Function.identity()));
        next.forEach((type, value) -> {
            ModelerContact contact = existing.get(type);
            if (contact == null) {
                this.contacts.add(new ModelerContact(this, type, value));
            } else {
                contact.updateValue(value);
            }
        });
        touch();
    }

    public void changeAvatar(String avatarKey) {
        this.avatarKey = avatarKey;
        touch();
    }

    /** 수상 경력 전체 교체 (화면 순서 = sortOrder) */
    public void replaceAwards(List<AwardValue> values) {
        this.awards.clear();
        for (int i = 0; i < values.size(); i++) {
            AwardValue v = values.get(i);
            this.awards.add(new ModelerAward(this, v.year(), v.contest(), v.prize(), i));
        }
        touch();
    }

    /**
     * 의뢰 설정 교체. 작업별 시작가는 (modeler, work_type) unique라서 전부 지우고 다시 넣으면
     * Hibernate flush 순서(INSERT가 DELETE보다 먼저)로 제약 위반이 나므로, 같은 작업 유형은 제자리 수정한다.
     * 시작가 구성이 실제로 바뀐 경우에만 priceUpdatedAt을 갱신한다.
     */
    public void updateCommission(CommissionStatus status, boolean priceVisible, List<PriceItemValue> values) {
        this.commissionStatus = status;
        this.priceVisible = priceVisible;

        Map<WorkType, ModelerPriceItem> existing = this.priceItems.stream()
            .collect(Collectors.toMap(ModelerPriceItem::getWorkType, Function.identity()));
        boolean changed = values.size() != existing.size();
        List<ModelerPriceItem> next = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            PriceItemValue v = values.get(i);
            ModelerPriceItem item = existing.get(v.workType());
            if (item == null) {
                item = new ModelerPriceItem(this, v.workType(), v.mode(), v.amount(), i);
                changed = true;
            } else {
                changed |= item.getMode() != v.mode() || !Objects.equals(item.getAmount(), v.amount()) || item.getSortOrder() != i;
                item.update(v.mode(), v.amount(), i);
            }
            next.add(item);
        }
        this.priceItems.retainAll(next);
        next.stream().filter(item -> !this.priceItems.contains(item)).forEach(this.priceItems::add);
        this.priceItems.sort(Comparator.comparingInt(ModelerPriceItem::getSortOrder));
        if (changed) {
            this.priceUpdatedAt = LocalDate.now();
        }
        touch();
    }

    /** 작품 등록/수정 시 목록 정렬용 활동 시각 갱신 */
    public void touchActivity() {
        this.lastActivityAt = LocalDateTime.now();
    }

    public boolean isOwnedBy(Long memberId) {
        return this.memberId.equals(memberId);
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
        this.lastActivityAt = this.updatedAt;
    }

    public record AwardValue(String year, String contest, String prize) {
    }

    public record PriceItemValue(WorkType workType, PriceMode mode, Integer amount) {
    }
}
