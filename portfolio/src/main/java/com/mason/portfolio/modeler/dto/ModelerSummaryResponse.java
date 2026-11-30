package com.mason.portfolio.modeler.dto;

import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.Modeler;

/**
 * 모델러 목록 카드.
 *
 * @param priceItems 카드의 '대표 시작가'(첫 항목) 표시용
 * @param coverUrls 최신 공개 작품 최대 3개의 대표 사진 썸네일 (첫 장이 가장 최신 = 대표작)
 */
public record ModelerSummaryResponse(
    Long id,
    String nickname,
    String avatarUrl,
    List<Genre> genres,
    CommissionStatus commissionStatus,
    boolean priceVisible,
    List<ModelerResponse.PriceItem> priceItems,
    List<String> coverUrls
) {

    public static ModelerSummaryResponse of(Modeler m, String avatarUrl, List<String> coverUrls) {
        return new ModelerSummaryResponse(
            m.getId(),
            m.getNickname(),
            avatarUrl,
            m.getGenres().stream().sorted().toList(),
            m.getCommissionStatus(),
            m.isPriceVisible(),
            m.getPriceItems().stream().map(p -> new ModelerResponse.PriceItem(p.getWorkType(), p.getMode(), p.getAmount())).toList(),
            coverUrls
        );
    }
}
