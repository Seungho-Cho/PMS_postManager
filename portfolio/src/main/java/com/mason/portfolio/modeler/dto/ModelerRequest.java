package com.mason.portfolio.modeler.dto;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.ContactType;
import com.mason.portfolio.modeler.entity.PriceMode;
import com.mason.portfolio.modeler.entity.WorkType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 모델러 정보 등록/수정 요청 (화면 전체를 한 번에 저장).
 *
 * @param contacts 공개할 연락처만 (종류 → 값). DISCORD는 값 없이 키만 있으면 공개
 */
public record ModelerRequest(
    @NotBlank(message = "모델러 닉네임을 입력해 주세요.")
    @Size(max = 30, message = "닉네임은 30자까지 쓸 수 있어요.")
    String nickname,

    @Size(max = 500, message = "소개는 500자까지 쓸 수 있어요.")
    String bio,

    Set<Genre> genres,

    @Valid
    @Size(max = 30, message = "수상 경력은 30개까지 등록할 수 있어요.")
    List<AwardRequest> awards,

    Map<ContactType, @Size(max = 300, message = "연락처는 300자까지 쓸 수 있어요.") String> contacts,

    @NotNull(message = "의뢰 상태를 골라 주세요.")
    CommissionStatus commissionStatus,

    boolean priceVisible,

    @Valid
    List<PriceItemRequest> priceItems,

    @NotNull(message = "페이지 공개 여부를 골라 주세요.")
    Visibility visibility
) {

    public record AwardRequest(
        @Size(max = 10) String year,
        @Size(max = 100, message = "대회명은 100자까지 쓸 수 있어요.") String contest,
        @Size(max = 100, message = "수상 내역은 100자까지 쓸 수 있어요.") String prize
    ) {
    }

    public record PriceItemRequest(
        @NotNull(message = "작업 유형을 골라 주세요.") WorkType workType,
        @NotNull(message = "가격 표시 방식을 골라 주세요.") PriceMode mode,
        @PositiveOrZero(message = "시작가는 0원 이상이어야 해요.") Integer amount
    ) {
    }
}
