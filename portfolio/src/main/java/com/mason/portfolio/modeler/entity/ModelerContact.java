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
 * 모델러 연락처 한 항목. 행이 있으면 공개, 없으면 비공개 (화면에서 공개를 끄면 값이 지워짐).
 * 모델러 목록의 "@주소" 검색 대상이기도 하다.
 */
@Entity
@Table(
    name = "modeler_contacts",
    uniqueConstraints = @UniqueConstraint(name = "uk_modeler_contact_type", columnNames = {"modeler_id", "contact_type"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModelerContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modeler_id", nullable = false)
    private Modeler modeler;

    @Enumerated(EnumType.STRING)
    @Column(name = "contact_type", nullable = false, length = 20)
    private ContactType type;

    /** DISCORD는 null (회원 정보에서 가져옴) */
    @Column(name = "contact_value", length = 300)
    private String value;

    ModelerContact(Modeler modeler, ContactType type, String value) {
        this.modeler = modeler;
        this.type = type;
        this.value = type == ContactType.DISCORD ? null : value;
    }

    void updateValue(String value) {
        this.value = type == ContactType.DISCORD ? null : value;
    }
}
