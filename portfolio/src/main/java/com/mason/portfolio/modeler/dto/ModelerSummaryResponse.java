package com.mason.portfolio.modeler.dto;

import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.Modeler;

/**
 * 모델러 목록 카드.
 *
 * @param priceItems 카드의 '대표 시작가'(첫 항목) 표시용
 * @param coverUrls 대표작 썸네일 (작품 기능 구현 전이라 지금은 빈 목록)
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

    public static ModelerSummaryResponse of(Modeler m, String avatarUrl) {
        return new ModelerSummaryResponse(
            m.getId(),
            m.getNickname(),
            avatarUrl,
            m.getGenres().stream().sorted().toList(),
            m.getCommissionStatus(),
            m.isPriceVisible(),
            m.getPriceItems().stream().map(p -> new ModelerResponse.PriceItem(p.getWorkType(), p.getMode(), p.getAmount())).toList(),
            List.of() // TODO: 작품 기능 구현 시 대표작 + 최근작 2장
        );
    }
}
