package com.mason.portfolio.work.dto;

import java.time.YearMonth;
import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.ImageUrls;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.work.entity.SaleStatus;
import com.mason.portfolio.work.entity.Work;

/**
 * 작품 카드 (전체 작품 목록, 모델러 상세, 이 모델러의 다른 작품).
 */
public record WorkSummaryResponse(
    Long id,
    String title,
    List<Genre> genres,
    String scale,
    String completedAt,
    SaleStatus saleStatus,
    Integer salePrice,
    boolean priceHidden,
    Visibility visibility,
    String coverThumbUrl,
    Long modelerId,
    String modelerNickname,
    String modelerAvatarUrl
) {

    public static WorkSummaryResponse of(Work w, String baseUrl) {
        return new WorkSummaryResponse(
            w.getId(), w.getTitle(), w.getGenres().stream().sorted().toList(), w.getScale(), formatYearMonth(w.getCompletedAt()),
            w.getSaleStatus(), w.getSalePrice(), w.isPriceHidden(), w.getVisibility(),
            w.getCoverPhoto() == null ? null : ImageUrls.of(baseUrl, w.getCoverPhoto().getThumbKey()),
            w.getModeler().getId(), w.getModeler().getNickname(), ImageUrls.of(baseUrl, w.getModeler().getAvatarKey())
        );
    }

    static String formatYearMonth(YearMonth ym) {
        return ym == null ? null : "%d.%02d".formatted(ym.getYear(), ym.getMonthValue());
    }
}
