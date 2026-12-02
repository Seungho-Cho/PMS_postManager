package com.mason.portfolio.modeler.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ModelerTest {

    private Modeler newModeler() {
        return new Modeler(1L, "모델러");
    }

    @Test
    void 시작가_교체시_같은_작업유형은_기존_행을_제자리_수정한다() {
        Modeler modeler = newModeler();
        modeler.updateCommission(CommissionStatus.OPEN, true, List.of(
            new Modeler.PriceItemValue(WorkType.BASIC_PAINT, PriceMode.AMOUNT, 50000),
            new Modeler.PriceItemValue(WorkType.DIORAMA, PriceMode.QUOTE, null)
        ));
        ModelerPriceItem basicPaint = modeler.getPriceItems().get(0);

        // 순서를 바꾸고 기본도색 금액 변경, 디오라마 제거, 전체완성 추가
        modeler.updateCommission(CommissionStatus.OPEN, true, List.of(
            new Modeler.PriceItemValue(WorkType.FULL_FINISH, PriceMode.W2, null),
            new Modeler.PriceItemValue(WorkType.BASIC_PAINT, PriceMode.AMOUNT, 60000)
        ));

        assertThat(modeler.getPriceItems()).extracting(ModelerPriceItem::getWorkType)
            .containsExactly(WorkType.FULL_FINISH, WorkType.BASIC_PAINT);
        // 같은 객체(=같은 행)가 수정됨 → DELETE+INSERT가 아니라 UPDATE라 unique 제약 위반 없음
        assertThat(modeler.getPriceItems().get(1)).isSameAs(basicPaint);
        assertThat(basicPaint.getAmount()).isEqualTo(60000);
        assertThat(basicPaint.getSortOrder()).isEqualTo(1);
    }

    @Test
    void 금액이_아닌_표시방식이면_금액을_저장하지_않는다() {
        Modeler modeler = newModeler();
        modeler.updateCommission(CommissionStatus.OPEN, true, List.of(
            new Modeler.PriceItemValue(WorkType.FULL_FINISH, PriceMode.W3, 99999)
        ));

        assertThat(modeler.getPriceItems().get(0).getAmount()).isNull();
    }

    @Test
    void 시작가가_그대로면_갱신일을_바꾸지_않는다() {
        Modeler modeler = newModeler();
        List<Modeler.PriceItemValue> items = List.of(new Modeler.PriceItemValue(WorkType.BASIC_PAINT, PriceMode.AMOUNT, 50000));
        modeler.updateCommission(CommissionStatus.OPEN, true, items);
        assertThat(modeler.getPriceUpdatedAt()).isEqualTo(LocalDate.now());

        // 의뢰 상태만 바꾼 저장: 갱신일이 바뀌면 안 되므로 확인용으로 과거 날짜를 넣어 둔다
        ReflectionTestUtils.setField(modeler, "priceUpdatedAt", LocalDate.of(2026, 1, 1));
        modeler.updateCommission(CommissionStatus.PAUSED, true, items);

        assertThat(modeler.getPriceUpdatedAt()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(modeler.getCommissionStatus()).isEqualTo(CommissionStatus.PAUSED);
    }

    @Test
    void 연락처는_값이_있는_항목만_공개되고_디스코드도_입력한_값을_저장한다() {
        Modeler modeler = newModeler();
        Map<ContactType, String> values = new LinkedHashMap<>();
        values.put(ContactType.DISCORD, " my_discord ");
        values.put(ContactType.X, " @alpha ");
        values.put(ContactType.EMAIL, "   ");
        values.put(ContactType.BLOG, null);
        modeler.replaceContacts(values);

        assertThat(modeler.getContacts()).extracting(ModelerContact::getType)
            .containsExactlyInAnyOrder(ContactType.DISCORD, ContactType.X);
        assertThat(modeler.getContacts()).filteredOn(c -> c.getType() == ContactType.DISCORD)
            .extracting(ModelerContact::getValue).containsExactly("my_discord");
        assertThat(modeler.getContacts()).filteredOn(c -> c.getType() == ContactType.X)
            .extracting(ModelerContact::getValue).containsExactly("@alpha");
    }

    @Test
    void 연락처_교체시_남는_항목은_제자리_수정하고_빠진_항목은_삭제한다() {
        Modeler modeler = newModeler();
        modeler.replaceContacts(Map.of(ContactType.X, "@old", ContactType.INSTAGRAM, "@ig"));
        ModelerContact x = modeler.getContacts().stream().filter(c -> c.getType() == ContactType.X).findFirst().orElseThrow();

        modeler.replaceContacts(Map.of(ContactType.X, "@new"));

        assertThat(modeler.getContacts()).containsExactly(x);
        assertThat(x.getValue()).isEqualTo("@new");
    }

    @Test
    void 수상경력은_입력_순서대로_저장된다() {
        Modeler modeler = newModeler();
        modeler.replaceAwards(List.of(
            new Modeler.AwardValue("2026", "대회 A", "금상"),
            new Modeler.AwardValue("2025", "대회 B", null)
        ));

        assertThat(modeler.getAwards()).extracting(ModelerAward::getContest).containsExactly("대회 A", "대회 B");
        assertThat(modeler.getAwards()).extracting(ModelerAward::getSortOrder).containsExactly(0, 1);
    }
}
