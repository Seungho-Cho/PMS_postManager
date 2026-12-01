package com.mason.web.portfolio;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import com.mason.core.member.MemberService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

class WorkApiIntegrationTest extends PortfolioIntegrationTestBase {

    @Autowired
    MemberService memberService;

    Long alice;
    Long bob;

    @BeforeEach
    void setUp() throws Exception {
        alice = memberService.syncOnLogin("2001", "alice_handle", "앨리스", null);
        bob = memberService.syncOnLogin("2002", "bob_handle", "밥", null);
        registerModeler(alice, "앨리스", "PUBLIC");
        registerModeler(bob, "밥", "PUBLIC");
    }

    // ---------- helpers ----------

    private void registerModeler(Long memberId, String nickname, String visibility) throws Exception {
        String json = """
            {"nickname": "%s", "genres": [], "awards": [], "contacts": {}, "commissionStatus": "OPEN",
             "priceVisible": true, "priceItems": [], "visibility": "%s"}
            """.formatted(nickname, visibility);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/portfolio/me/modeler")
                .with(loginAs(memberId)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isCreated());
    }

    private static String workJson(String title, String genres, String kitName, String visibility, String sale, String photos, int cover) {
        return """
            {"title": "%s", "genres": [%s], "scale": "1/144", "maker": "반다이", "kitName": "%s", "completedAt": "2026.11",
             "workPeriod": "약 3주", "description": "설명", "visibility": "%s", "saleStatus": "%s", "salePrice": 150000,
             "priceHidden": false, "photos": [%s], "coverIndex": %d}
            """.formatted(title, genres, kitName, visibility, sale, photos, cover);
    }

    private static MockMultipartFile workPart(String json) {
        return new MockMultipartFile("work", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions create(Long memberId, String json, int fileCount) throws Exception {
        MockMultipartHttpServletRequestBuilder req = multipart("/api/portfolio/me/works").file(workPart(json));
        for (int i = 0; i < fileCount; i++) {
            req.file(image("files", 800, 600));
        }
        return mockMvc.perform(req.with(loginAs(memberId)).with(csrf()));
    }

    /** 사진 1장짜리 작품을 등록하고 id를 돌려준다 */
    private Long createSimple(Long memberId, String title, String genres, String kitName, String visibility, String sale) throws Exception {
        String body = create(memberId, workJson(title, genres, kitName, visibility, sale, "{\"fileIndex\": 0}", 0), 1)
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Thread.sleep(5); // 최신순 정렬 확인용으로 등록 시각을 벌림
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // ---------- tests ----------

    @Nested
    class 등록 {

        @Test
        void 사진과_함께_등록하면_대표사진과_순서가_저장되고_R2에_표시용과_썸네일이_올라간다() throws Exception {
            create(alice, workJson("RX-78-2", "\"GUNPLA\"", "HG RX-78-2", "PUBLIC", "ON",
                    "{\"fileIndex\": 0}, {\"fileIndex\": 1}", 1), 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("RX-78-2"))
                .andExpect(jsonPath("$.completedAt").value("2026.11"))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.photos", hasSize(2)))
                .andExpect(jsonPath("$.photos[*].cover", contains(false, true)))
                .andExpect(jsonPath("$.photos[0].imageUrl", startsWith("https://cdn.test/member/" + alice + "/works/")))
                .andExpect(jsonPath("$.salePrice").value(150000));

            // 사진 2장 × (표시용 + 썸네일)
            verify(r2Client, times(4)).upload(argThat(k -> k.startsWith("member/" + alice + "/works/")), any(byte[].class), eq("image/jpeg"));
        }

        @Test
        void 관련_링크는_순서대로_저장되고_빈_제목은_null이며_수정하면_통째로_바뀐다() throws Exception {
            String json = workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0)
                .replace("\"coverIndex\"", """
                    "links": [{"url": "https://www.mmzone.co.kr/view?id=1", "title": "  "},
                              {"url": "https://blog.naver.com/me/1", "title": "작업기 1편"}], "coverIndex\"""");
            String body = create(alice, json, 1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.links[*].url", contains("https://www.mmzone.co.kr/view?id=1", "https://blog.naver.com/me/1")))
                .andExpect(jsonPath("$.links[0].title").doesNotExist())
                .andExpect(jsonPath("$.links[1].title").value("작업기 1편"))
                .andReturn().getResponse().getContentAsString();
            long workId = ((Number) JsonPath.read(body, "$.id")).longValue();
            long photoId = ((Number) JsonPath.read(body, "$.photos[0].id")).longValue();

            String update = workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"existingId\": %d}".formatted(photoId), 0)
                .replace("\"coverIndex\"", "\"links\": [{\"url\": \"https://x.com/me/status/1\", \"title\": null}], \"coverIndex\"");
            mockMvc.perform(multipart(HttpMethod.PUT, "/api/portfolio/me/works/" + workId)
                    .file(workPart(update)).with(loginAs(alice)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.links[*].url", contains("https://x.com/me/status/1")));
        }

        @Test
        void http가_아닌_관련_링크는_업로드하지_않고_400() throws Exception {
            String json = workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0)
                .replace("\"coverIndex\"", "\"links\": [{\"url\": \"javascript:alert(1)\"}], \"coverIndex\"");
            create(alice, json, 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("관련 링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있어요."));

            verify(r2Client, never()).upload(any(), any(byte[].class), any());
        }

        @Test
        void 모델러_정보_등록_전에는_404() throws Exception {
            Long carol = memberService.syncOnLogin("2003", "carol", "캐롤", null);

            create(carol, workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0), 1)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("모델러 정보를 먼저 등록해 주세요."));
        }

        @Test
        void 장르가_없으면_400() throws Exception {
            create(alice, workJson("작품", "", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0), 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("장르를 1개 이상 골라 주세요."));
        }

        @Test
        void 완성_연월_형식이_틀리면_400() throws Exception {
            String json = workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0)
                .replace("\"2026.11\"", "\"작년 겨울\"");
            create(alice, json, 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("완성 연월은 2026.11 형식으로 입력해 주세요."));
        }

        @Test
        void 대표사진_위치나_파일_번호가_틀리면_업로드하지_않고_400() throws Exception {
            create(alice, workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 3), 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("대표 사진을 골라 주세요."));
            create(alice, workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 5}", 0), 1)
                .andExpect(status().isBadRequest());

            verify(r2Client, times(0)).upload(any(), any(), any());
        }

        @Test
        void 허용되지_않은_주소의_사진은_가져오지_않는다() throws Exception {
            // 내부망 주소 등 임의 URL을 서버가 요청하지 않도록 (SSRF 방지)
            create(alice, workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"url\": \"http://169.254.169.254/latest\"}", 0), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("디스코드나 MMZ 사진 링크만 가져올 수 있어요."));
        }

        @Test
        void 비로그인은_등록할_수_없다() throws Exception {
            mockMvc.perform(multipart("/api/portfolio/me/works")
                    .file(workPart(workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0)))
                    .file(image("files", 100, 100)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        }
    }

    @Nested
    class 수정과_삭제 {

        @Test
        void 기존_사진_유지_순서변경_새파일_추가가_한번에_반영된다() throws Exception {
            String body = create(alice, workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE",
                    "{\"fileIndex\": 0}, {\"fileIndex\": 1}", 0), 2)
                .andReturn().getResponse().getContentAsString();
            long workId = ((Number) JsonPath.read(body, "$.id")).longValue();
            long first = ((Number) JsonPath.read(body, "$.photos[0].id")).longValue();
            long second = ((Number) JsonPath.read(body, "$.photos[1].id")).longValue();

            // 첫 사진 삭제, 두 번째 사진을 뒤로, 새 파일을 앞에, 대표는 새 파일
            String update = workJson("수정된 작품", "\"AFV\"", "", "PRIVATE", "SOLD",
                "{\"fileIndex\": 0}, {\"existingId\": %d}".formatted(second), 0);
            mockMvc.perform(multipart(HttpMethod.PUT, "/api/portfolio/me/works/" + workId)
                    .file(workPart(update)).file(image("files", 300, 300))
                    .with(loginAs(alice)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("수정된 작품"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"))
                .andExpect(jsonPath("$.photos", hasSize(2)))
                .andExpect(jsonPath("$.photos[1].id").value((int) second))
                .andExpect(jsonPath("$.photos[0].cover").value(true))
                .andExpect(jsonPath("$.photos[*].id", everyItem(org.hamcrest.Matchers.not((int) first))));
        }

        @Test
        void 다른_사람의_사진_id를_섞으면_400() throws Exception {
            Long bobWork = createSimple(bob, "밥 작품", "\"AFV\"", "", "PUBLIC", "NONE");
            long bobPhoto = ((Number) JsonPath.read(mockMvc.perform(get("/api/portfolio/works/" + bobWork))
                .andReturn().getResponse().getContentAsString(), "$.photos[0].id")).longValue();
            Long aliceWork = createSimple(alice, "앨리스 작품", "\"GUNPLA\"", "", "PUBLIC", "NONE");

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/portfolio/me/works/" + aliceWork)
                    .file(workPart(workJson("작품", "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"existingId\": %d}".formatted(bobPhoto), 0)))
                    .with(loginAs(alice)).with(csrf()))
                .andExpect(status().isBadRequest());
        }

        @Test
        void 다른_사람의_작품은_수정도_삭제도_못한다() throws Exception {
            Long bobWork = createSimple(bob, "밥 작품", "\"AFV\"", "", "PUBLIC", "NONE");

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/portfolio/me/works/" + bobWork)
                    .file(workPart(workJson("가로채기", "\"AFV\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0)))
                    .file(image("files", 100, 100)).with(loginAs(alice)).with(csrf()))
                .andExpect(status().isNotFound());
            mockMvc.perform(delete("/api/portfolio/me/works/" + bobWork).with(loginAs(alice)).with(csrf()))
                .andExpect(status().isNotFound());
        }

        @Test
        void 삭제하면_204이고_더_이상_조회되지_않는다() throws Exception {
            Long workId = createSimple(alice, "작품", "\"GUNPLA\"", "", "PUBLIC", "NONE");

            mockMvc.perform(delete("/api/portfolio/me/works/" + workId).with(loginAs(alice)).with(csrf()))
                .andExpect(status().isNoContent());
            mockMvc.perform(get("/api/portfolio/works/" + workId)).andExpect(status().isNotFound());
        }
    }

    @Nested
    class 화면 {

        @Autowired
        com.mason.core.config.AppConfigService appConfigService;

        @Test
        void 오픈카톡_주소는_관리자_설정값이_있을_때만_모델러_상세에_실린다() throws Exception {
            mockMvc.perform(get("/portfolio/modelers/1"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                    .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("data-open-chat-url"))));

            appConfigService.create("web.kakaotalk.url", "https://pf.kakao.com/_test/chat");

            mockMvc.perform(get("/portfolio/modelers/1"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                    .string(org.hamcrest.Matchers.containsString("data-open-chat-url=\"https://pf.kakao.com/_test/chat\"")));
        }

        @Test
        void 작품_등록과_수정_화면이_설치_가이드와_북마클릿_스크립트를_포함해_렌더링된다() throws Exception {
            for (String url : new String[] {"/portfolio/me/works/new", "/portfolio/me/works/1/edit"}) {
                mockMvc.perform(get(url).with(loginAs(alice)))
                    .andExpect(status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.allOf(
                            org.hamcrest.Matchers.containsString("id=\"mmzGuideModal\""),
                            org.hamcrest.Matchers.containsString("/js/portfolio/mmz-bookmarklet.js"))));
            }
            mockMvc.perform(get("/js/portfolio/mmz-bookmarklet.js"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                    .string(org.hamcrest.Matchers.containsString("const MMZ_BOOKMARKLET = \"javascript:")));
        }
    }

    @Nested
    class 조회 {

        @Test
        void 전체_목록은_공개_작품만_최신순이고_검색과_필터가_된다() throws Exception {
            createSimple(alice, "자쿠", "\"GUNPLA\"", "MG 자쿠 II", "PUBLIC", "ON");
            createSimple(alice, "비공개 작품", "\"GUNPLA\"", "", "PRIVATE", "NONE");
            createSimple(bob, "티거", "\"AFV\"", "1/35 Tiger I", "PUBLIC", "SOLD");

            mockMvc.perform(get("/api/portfolio/works"))
                .andExpect(jsonPath("$.content[*].title", contains("티거", "자쿠")))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));
            mockMvc.perform(get("/api/portfolio/works").param("sort", "OLDEST"))
                .andExpect(jsonPath("$.content[*].title", contains("자쿠", "티거")));
            // 키트명 / 모델러 닉네임 검색
            mockMvc.perform(get("/api/portfolio/works").param("keyword", "tiger"))
                .andExpect(jsonPath("$.content[*].title", contains("티거")));
            mockMvc.perform(get("/api/portfolio/works").param("keyword", "앨리스"))
                .andExpect(jsonPath("$.content[*].title", contains("자쿠")));
            mockMvc.perform(get("/api/portfolio/works").param("genre", "AFV"))
                .andExpect(jsonPath("$.content[*].title", contains("티거")));
            mockMvc.perform(get("/api/portfolio/works").param("sale", "ON"))
                .andExpect(jsonPath("$.content[*].title", contains("자쿠")));
        }

        @Test
        void 비공개_모델러의_작품은_공개로_골라도_목록에_나오지_않는다() throws Exception {
            createSimple(alice, "앨리스 작품", "\"GUNPLA\"", "", "PUBLIC", "NONE");
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/portfolio/me/modeler")
                    .with(loginAs(alice)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"nickname": "앨리스", "genres": [], "awards": [], "contacts": {}, "commissionStatus": "OPEN",
                         "priceVisible": true, "priceItems": [], "visibility": "PRIVATE"}
                        """))
                .andExpect(status().isOk());

            mockMvc.perform(get("/api/portfolio/works")).andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        void 페이지는_24개씩이고_다음_페이지_여부를_알려준다() throws Exception {
            for (int i = 0; i < 25; i++) {
                create(alice, workJson("작품" + i, "\"GUNPLA\"", "", "PUBLIC", "NONE", "{\"fileIndex\": 0}", 0), 1)
                    .andExpect(status().isCreated());
            }

            mockMvc.perform(get("/api/portfolio/works"))
                .andExpect(jsonPath("$.content", hasSize(24)))
                .andExpect(jsonPath("$.totalCount").value(25))
                .andExpect(jsonPath("$.hasNext").value(true));
            mockMvc.perform(get("/api/portfolio/works").param("page", "1"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.hasNext").value(false));
        }

        @Test
        void 비공개_작품_상세와_모델러별_목록은_본인에게만_보인다() throws Exception {
            Long hidden = createSimple(alice, "비공개 작품", "\"GUNPLA\"", "", "PRIVATE", "NONE");
            createSimple(alice, "공개 작품", "\"GUNPLA\"", "", "PUBLIC", "NONE");
            long modelerId = ((Number) JsonPath.read(mockMvc.perform(get("/api/portfolio/me/modeler").with(loginAs(alice)))
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();

            mockMvc.perform(get("/api/portfolio/works/" + hidden).with(loginAs(bob))).andExpect(status().isNotFound());
            mockMvc.perform(get("/api/portfolio/works/" + hidden).with(loginAs(alice)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mine").value(true));

            mockMvc.perform(get("/api/portfolio/modelers/" + modelerId + "/works"))
                .andExpect(jsonPath("$[*].title", contains("공개 작품")));
            mockMvc.perform(get("/api/portfolio/modelers/" + modelerId + "/works").with(loginAs(alice)))
                .andExpect(jsonPath("$[*].title", contains("공개 작품", "비공개 작품")));
        }

        @Test
        void 모델러_카드_썸네일은_최신_공개_작품_3개의_대표사진이다() throws Exception {
            for (int i = 0; i < 4; i++) {
                createSimple(alice, "작품" + i, "\"GUNPLA\"", "", "PUBLIC", "NONE");
            }

            mockMvc.perform(get("/api/portfolio/modelers").param("keyword", "앨리스"))
                .andExpect(jsonPath("$[0].coverUrls", hasSize(3)))
                .andExpect(jsonPath("$[0].coverUrls[0]", startsWith("https://cdn.test/member/" + alice + "/works/")))
                .andExpect(jsonPath("$[0].coverUrls[0]", org.hamcrest.Matchers.endsWith("-thumb.jpg")));
        }
    }
}
