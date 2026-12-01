package com.mason.portfolio.work.dto;

import java.util.List;
import java.util.Set;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.work.entity.SaleStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 작품 등록/수정 요청 (multipart의 "work" 파트, JSON). 새 사진 파일은 "files" 파트로 따로 온다.
 *
 * @param completedAt 완성 연월 "2026.11" 또는 "2026-11"
 * @param photos 화면 순서대로의 사진 목록
 * @param coverIndex photos 중 대표 사진 위치
 */
public record WorkRequest(
    @NotBlank(message = "작품명을 입력해 주세요.")
    @Size(max = 100, message = "작품명은 100자까지 쓸 수 있어요.")
    String title,

    @NotEmpty(message = "장르를 1개 이상 골라 주세요.")
    Set<Genre> genres,

    @Size(max = 30, message = "스케일은 30자까지 쓸 수 있어요.") String scale,
    @Size(max = 50, message = "제조사는 50자까지 쓸 수 있어요.") String maker,
    @Size(max = 100, message = "키트명은 100자까지 쓸 수 있어요.") String kitName,

    @Pattern(regexp = "^\\s*$|^\\d{4}[.\\-]\\d{1,2}$", message = "완성 연월은 2026.11 형식으로 입력해 주세요.")
    String completedAt,

    @Size(max = 50, message = "작업 기간은 50자까지 쓸 수 있어요.") String workPeriod,
    @Size(max = 2000, message = "설명은 2000자까지 쓸 수 있어요.") String description,

    @NotNull(message = "공개 여부를 골라 주세요.") Visibility visibility,
    @NotNull(message = "판매 여부를 골라 주세요.") SaleStatus saleStatus,
    @PositiveOrZero(message = "판매 가격은 0원 이상이어야 해요.") Integer salePrice,
    boolean priceHidden,

    @NotEmpty(message = "사진을 1장 이상 넣어 주세요.")
    @Size(max = 30, message = "사진은 최대 30장까지 넣을 수 있어요.")
    @Valid
    List<PhotoRequest> photos,

    int coverIndex,

    @Valid
    @Size(max = 10, message = "관련 링크는 최대 10개까지 넣을 수 있어요.")
    List<LinkRequest> links
) {

    /**
     * 관련 링크 한 줄. 상세 화면에서 href로 그대로 쓰므로 http(s) 주소만 받는다 (javascript: 등 차단).
     */
    public record LinkRequest(
        @NotBlank(message = "관련 링크 주소를 입력해 주세요.")
        @Size(max = 500, message = "링크 주소는 500자까지 쓸 수 있어요.")
        @Pattern(regexp = "^https?://\\S+$", message = "관련 링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있어요.")
        String url,

        @Size(max = 100, message = "링크 제목은 100자까지 쓸 수 있어요.")
        String title
    ) {
    }

    /**
     * 사진 한 장: 기존 사진(existingId) / 새 파일(fileIndex, files 파트의 위치) / 가져오기(url, 디스코드·MMZ) 중 정확히 하나.
     */
    public record PhotoRequest(Long existingId, Integer fileIndex, String url) {

        @AssertTrue(message = "사진 정보가 올바르지 않아요.")
        public boolean isExactlyOneSource() {
            int count = (existingId != null ? 1 : 0) + (fileIndex != null ? 1 : 0) + (url != null && !url.isBlank() ? 1 : 0);
            return count == 1;
        }
    }
}
