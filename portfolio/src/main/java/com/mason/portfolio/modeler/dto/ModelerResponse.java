package com.mason.portfolio.modeler.dto;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.modeler.entity.CommissionStatus;
import com.mason.portfolio.modeler.entity.ContactType;
import com.mason.portfolio.modeler.entity.Modeler;
import com.mason.portfolio.modeler.entity.PriceMode;
import com.mason.portfolio.modeler.entity.WorkType;

/**
 * 모델러 상세 (공개 페이지 / 본인 수정 화면 공용).
 *
 * @param mine 로그인한 본인의 모델러인지
 * @param contacts 공개한 연락처, ContactType 선언 순서. DISCORD 값이 없는 예전 행은 회원의 Discord 계정명
 */
public record ModelerResponse(
    Long id,
    String nickname,
    String avatarUrl,
    String bio,
    List<Genre> genres,
    List<Award> awards,
    List<Contact> contacts,
    CommissionStatus commissionStatus,
    boolean priceVisible,
    List<PriceItem> priceItems,
    LocalDate priceUpdatedAt,
    Visibility visibility,
    boolean mine
) {

    public static ModelerResponse of(Modeler m, String avatarUrl, String discordHandle, boolean mine) {
        return new ModelerResponse(
            m.getId(),
            m.getNickname(),
            avatarUrl,
            m.getBio(),
            m.getGenres().stream().sorted().toList(),
            m.getAwards().stream().map(a -> new Award(a.getYear(), a.getContest(), a.getPrize())).toList(),
            m.getContacts().stream()
                .sorted(Comparator.comparing(c -> c.getType()))
                .map(c -> new Contact(c.getType(), c.getType() == ContactType.DISCORD && c.getValue() == null ? discordHandle : c.getValue()))
                .toList(),
            m.getCommissionStatus(),
            m.isPriceVisible(),
            m.getPriceItems().stream().map(p -> new PriceItem(p.getWorkType(), p.getMode(), p.getAmount())).toList(),
            m.getPriceUpdatedAt(),
            m.getVisibility(),
            mine
        );
    }

    public record Award(String year, String contest, String prize) {
    }

    public record Contact(ContactType type, String value) {
    }

    public record PriceItem(WorkType workType, PriceMode mode, Integer amount) {
    }
}
