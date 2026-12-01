package com.mason.portfolio.work.dto;

import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.ImageUrls;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.work.entity.SaleStatus;
import com.mason.portfolio.work.entity.Work;

/**
 * 작품 상세 (공개 페이지 / 본인 수정 화면 공용).
 *
 * @param completedAt "2026.11" 형식 (화면 표시 그대로)
 * @param salePrice 가격 비공개면 null
 * @param mine 로그인한 본인 작품인지
 */
public record WorkResponse(
    Long id,
    String title,
    List<Genre> genres,
    String scale,
    String maker,
    String kitName,
    String completedAt,
    String workPeriod,
    String description,
    Visibility visibility,
    SaleStatus saleStatus,
    Integer salePrice,
    boolean priceHidden,
    List<Photo> photos,
    List<Link> links,
    Long modelerId,
    String modelerNickname,
    String modelerAvatarUrl,
    boolean mine
) {

    public static WorkResponse of(Work w, String baseUrl, boolean mine) {
        return new WorkResponse(
            w.getId(), w.getTitle(), w.getGenres().stream().sorted().toList(),
            w.getScale(), w.getMaker(), w.getKitName(),
            WorkSummaryResponse.formatYearMonth(w.getCompletedAt()), w.getWorkPeriod(), w.getDescription(),
            w.getVisibility(), w.getSaleStatus(), w.getSalePrice(), w.isPriceHidden(),
            w.getPhotos().stream()
                .map(p -> new Photo(p.getId(), ImageUrls.of(baseUrl, p.getImageKey()), ImageUrls.of(baseUrl, p.getThumbKey()), p.isCover()))
                .toList(),
            w.getLinks().stream().map(l -> new Link(l.getUrl(), l.getTitle())).toList(),
            w.getModeler().getId(), w.getModeler().getNickname(), ImageUrls.of(baseUrl, w.getModeler().getAvatarKey()),
            mine
        );
    }

    public record Photo(Long id, String imageUrl, String thumbUrl, boolean cover) {
    }

    /** @param title 입력하지 않았으면 null */
    public record Link(String url, String title) {
    }
}
