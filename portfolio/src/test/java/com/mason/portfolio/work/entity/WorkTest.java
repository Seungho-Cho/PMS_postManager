package com.mason.portfolio.work.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import com.mason.portfolio.common.Genre;
import com.mason.portfolio.common.Visibility;
import com.mason.portfolio.modeler.entity.Modeler;

import org.junit.jupiter.api.Test;

class WorkTest {

    private final Modeler modeler = new Modeler(1L, "모델러");

    private static WorkPhoto photo(String name) {
        return new WorkPhoto("member/1/works/" + name + ".jpg", "member/1/works/" + name + "-thumb.jpg");
    }

    private static Work.WorkInfo info(SaleStatus sale, Integer price, boolean hidden) {
        return new Work.WorkInfo("작품", Set.of(Genre.GUNPLA), "1/144", "반다이", "RX-78-2", YearMonth.of(2026, 11),
            "약 3주", "설명", Visibility.PUBLIC, sale, price, hidden);
    }

    @Test
    void 사진_교체시_남는_사진은_같은_객체로_순서와_대표만_바뀌고_빠진_사진을_돌려준다() {
        Work work = new Work(modeler);
        WorkPhoto a = photo("a");
        WorkPhoto b = photo("b");
        WorkPhoto c = photo("c");
        work.replacePhotos(List.of(a, b, c), 0);

        WorkPhoto d = photo("d");
        List<WorkPhoto> removed = work.replacePhotos(List.of(c, d, a), 1);

        assertThat(removed).containsExactly(b);
        assertThat(work.getPhotos()).containsExactly(c, d, a);
        assertThat(work.getPhotos()).extracting(WorkPhoto::getSortOrder).containsExactly(0, 1, 2);
        assertThat(work.getCoverPhoto()).isSameAs(d);
        assertThat(work.getPhotos()).filteredOn(WorkPhoto::isCover).hasSize(1);
    }

    @Test
    void 사진은_1장_이상_30장_이하이고_대표가_있어야_한다() {
        Work work = new Work(modeler);
        List<WorkPhoto> thirtyOne = new ArrayList<>();
        IntStream.range(0, 31).forEach(i -> thirtyOne.add(photo("p" + i)));

        assertThatThrownBy(() -> work.replacePhotos(List.of(), 0)).hasMessageContaining("1장 이상");
        assertThatThrownBy(() -> work.replacePhotos(thirtyOne, 0)).hasMessageContaining("최대 30장");
        assertThatThrownBy(() -> work.replacePhotos(List.of(photo("a")), 1)).hasMessageContaining("대표 사진");
    }

    @Test
    void 판매하지_않으면_가격과_비공개_표시를_비운다() {
        Work work = new Work(modeler);
        work.updateInfo(info(SaleStatus.NONE, 150000, true));

        assertThat(work.getSaleStatus()).isEqualTo(SaleStatus.NONE);
        assertThat(work.getSalePrice()).isNull();
        assertThat(work.isPriceHidden()).isFalse();
    }

    @Test
    void 가격_비공개면_금액을_저장하지_않는다() {
        Work work = new Work(modeler);
        work.updateInfo(info(SaleStatus.ON, 150000, true));

        assertThat(work.getSalePrice()).isNull();
        assertThat(work.isPriceHidden()).isTrue();

        work.updateInfo(info(SaleStatus.SOLD, 150000, false));
        assertThat(work.getSalePrice()).isEqualTo(150000);
    }

    @Test
    void 장르가_없으면_거절한다() {
        Work work = new Work(modeler);
        Work.WorkInfo noGenre = new Work.WorkInfo("작품", Set.of(), null, null, null, null, null, null,
            Visibility.PUBLIC, SaleStatus.NONE, null, false);

        assertThatThrownBy(() -> work.updateInfo(noGenre)).hasMessageContaining("장르");
    }

    @Test
    void 관련_링크는_순서대로_전체_교체되고_10개를_넘으면_거절한다() {
        Work work = new Work(modeler);
        work.replaceLinks(List.of(new WorkLink("https://a.test", null), new WorkLink("https://b.test", "작업기")));
        work.replaceLinks(List.of(new WorkLink("https://c.test", null), new WorkLink("https://a.test", null)));

        assertThat(work.getLinks()).extracting(WorkLink::getUrl).containsExactly("https://c.test", "https://a.test");

        List<WorkLink> eleven = IntStream.range(0, 11).mapToObj(i -> new WorkLink("https://l" + i + ".test", null)).toList();
        assertThatThrownBy(() -> work.replaceLinks(eleven)).hasMessageContaining("최대 10개");
    }

    @Test
    void 작품과_모델러_페이지가_모두_공개여야_다른_사람에게_보인다() {
        Work work = new Work(modeler);
        work.updateInfo(info(SaleStatus.NONE, null, false));
        assertThat(work.isPubliclyVisible()).isTrue();

        modeler.updateBasic("모델러", null, Set.of(), Visibility.PRIVATE);
        assertThat(work.isPubliclyVisible()).isFalse();
    }
}
