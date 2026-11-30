package com.mason.web.portfolio;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import com.mason.core.member.MemberService;
import com.mason.core.r2.R2Client;
import com.mason.core.r2.R2ClientProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 모델러 API 통합 테스트: 보안 규칙 + @CurrentMemberId 주입 + 검증/에러 응답 + 서비스 + QueryDSL + 실제 Postgres 제약까지 한 흐름으로 확인.
 * 각 테스트는 트랜잭션 롤백으로 격리된다 (MockMvc는 같은 스레드에서 실행되어 테스트 트랜잭션을 공유).
 */
@SpringBootTest(properties = {
    // application.yml이 요구하는 환경변수 (실제 접속 정보는 @ServiceConnection이 대체)
    "DB_HOST=unused", "DB_NAME=unused", "DB_USERNAME=unused", "DB_PASSWORD=unused",
    "APP_BASE_URL=http://localhost", "DISCORD_CLIENT_ID=test", "DISCORD_CLIENT_SECRET=test", "DISCORD_GUILD_ID=1",
    "spring.kafka.listener.auto-startup=false",
})
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class ModelerApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberService memberService;

    /** R2는 외부 서비스라 가짜로 대체 (프로필 사진 테스트용) */
    @MockitoBean
    R2ClientProvider r2ClientProvider;

    Long alice;
    Long bob;

    @BeforeEach
    void setUp() {
        alice = memberService.syncOnLogin("1001", "alice_handle", "앨리스", null);
        bob = memberService.syncOnLogin("1002", "bob_handle", "밥", null);
    }

    private static RequestPostProcessor loginAs(Long memberId) {
        return oauth2Login().attributes(a -> a.put("memberId", memberId));
    }

    private static String profileJson(String nickname, String genres, String priceItems, String contacts, String visibility) {
        return """
            {
              "nickname": "%s",
              "bio": "소개",
              "genres": [%s],
              "awards": [{"year": "2026", "contest": "대회 A", "prize": "금상"}, {"year": "", "contest": " ", "prize": ""}],
              "contacts": {%s},
              "commissionStatus": "OPEN",
              "priceVisible": true,
              "priceItems": [%s],
              "visibility": "%s"
            }
            """.formatted(nickname, genres, contacts, priceItems, visibility);
    }

    private static String defaultProfile(String nickname) {
        return profileJson(nickname, "\"GUNPLA\"", "{\"workType\": \"BASIC_PAINT\", \"mode\": \"AMOUNT\", \"amount\": 50000}",
            "\"DISCORD\": \"\", \"X\": \"@alice_x\"", "PUBLIC");
    }

    private void register(Long memberId, String json) throws Exception {
        mockMvc.perform(post("/api/portfolio/me/modeler").with(loginAs(memberId)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isCreated());
    }

    private Long registeredId(Long memberId) throws Exception {
        String body = mockMvc.perform(get("/api/portfolio/me/modeler").with(loginAs(memberId)))
            .andReturn().getResponse().getContentAsString();
        return Long.valueOf(body.replaceAll(".*?\"id\":(\\d+).*", "$1"));
    }

    @Nested
    class 내_모델러_정보 {

        @Test
        void 등록_전에는_204() throws Exception {
            mockMvc.perform(get("/api/portfolio/me/modeler").with(loginAs(alice)))
                .andExpect(status().isNoContent());
        }

        @Test
        void 등록하면_201과_저장된_정보를_돌려주고_다시_조회된다() throws Exception {
            mockMvc.perform(post("/api/portfolio/me/modeler").with(loginAs(alice)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(defaultProfile("앨리스모델러")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nickname").value("앨리스모델러"))
                .andExpect(jsonPath("$.mine").value(true))
                // 대회명이 빈 수상 경력 행은 저장하지 않음
                .andExpect(jsonPath("$.awards", hasSize(1)))
                // 디스코드 연락처 값은 회원의 Discord 계정명
                .andExpect(jsonPath("$.contacts[0].type").value("DISCORD"))
                .andExpect(jsonPath("$.contacts[0].value").value("alice_handle"))
                .andExpect(jsonPath("$.contacts[1].value").value("@alice_x"));

            mockMvc.perform(get("/api/portfolio/me/modeler").with(loginAs(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceItems[0].workType").value("BASIC_PAINT"))
                .andExpect(jsonPath("$.priceItems[0].amount").value(50000));
        }

        @Test
        void 회원당_하나만_등록할_수_있다() throws Exception {
            register(alice, defaultProfile("앨리스"));

            mockMvc.perform(post("/api/portfolio/me/modeler").with(loginAs(alice)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(defaultProfile("또등록")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 모델러 정보를 등록했어요."));
        }

        @Test
        void 수정하면_시작가_순서변경과_연락처_비공개가_반영된다() throws Exception {
            register(alice, profileJson("앨리스", "\"GUNPLA\"",
                "{\"workType\": \"BASIC_PAINT\", \"mode\": \"AMOUNT\", \"amount\": 50000},"
                    + "{\"workType\": \"DIORAMA\", \"mode\": \"QUOTE\"}",
                "\"DISCORD\": \"\", \"X\": \"@alice_x\"", "PUBLIC"));

            // 같은 작업 유형을 남긴 채 순서·내용 변경 (unique 제약이 있어 제자리 수정이 안 되면 여기서 실패)
            mockMvc.perform(put("/api/portfolio/me/modeler").with(loginAs(alice)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(profileJson("앨리스2", "\"AFV\", \"FIGURE\"",
                        "{\"workType\": \"DIORAMA\", \"mode\": \"W2\"},"
                            + "{\"workType\": \"BASIC_PAINT\", \"mode\": \"AMOUNT\", \"amount\": 60000}",
                        "\"X\": \"@alice_x\"", "PUBLIC")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("앨리스2"))
                .andExpect(jsonPath("$.genres", contains("AFV", "FIGURE")))
                .andExpect(jsonPath("$.priceItems[*].workType", contains("DIORAMA", "BASIC_PAINT")))
                .andExpect(jsonPath("$.priceItems[1].amount").value(60000))
                // 디스코드 공개를 끔 → 행 삭제
                .andExpect(jsonPath("$.contacts[*].type", contains("X")));
        }

        @Test
        void 등록_전에_수정하면_404() throws Exception {
            mockMvc.perform(put("/api/portfolio/me/modeler").with(loginAs(alice)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(defaultProfile("앨리스")))
                .andExpect(status().isNotFound());
        }
    }

    @Nested
    class 입력값_검증 {

        @Test
        void 닉네임이_비면_400과_화면용_메시지() throws Exception {
            mockMvc.perform(post("/api/portfolio/me/modeler").with(loginAs(alice)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(defaultProfile(" ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("모델러 닉네임을 입력해 주세요."));
        }

        @Test
        void 작업_유형이_중복되면_400() throws Exception {
            String json = profileJson("앨리스", "",
                "{\"workType\": \"BASIC_PAINT\", \"mode\": \"QUOTE\"}, {\"workType\": \"BASIC_PAINT\", \"mode\": \"W1\"}",
                "", "PUBLIC");

            mockMvc.perform(post("/api/portfolio/me/modeler").with(loginAs(alice)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", startsWith("같은 작업 유형을 두 번 넣을 수 없어요")));
        }
    }

    @Nested
    class 보안 {

        @Test
        void 비로그인은_내_정보_API에_접근할_수_없다() throws Exception {
            mockMvc.perform(get("/api/portfolio/me/modeler"))
                .andExpect(status().is3xxRedirection());
        }

        @Test
        void CSRF_토큰_없이는_등록할_수_없다() throws Exception {
            mockMvc.perform(post("/api/portfolio/me/modeler").with(loginAs(alice))
                    .contentType(MediaType.APPLICATION_JSON).content(defaultProfile("앨리스")))
                .andExpect(status().isForbidden());
        }

        @Test
        void 목록과_상세는_비로그인도_볼_수_있다() throws Exception {
            register(alice, defaultProfile("앨리스"));

            mockMvc.perform(get("/api/portfolio/modelers")).andExpect(status().isOk());
            mockMvc.perform(get("/api/portfolio/modelers/" + registeredId(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mine").value(false));
        }
    }

    @Nested
    class 공개_목록과_상세 {

        @BeforeEach
        void registerModelers() throws Exception {
            register(alice, profileJson("앨리스", "\"GUNPLA\", \"DIORAMA\"",
                "{\"workType\": \"BASIC_PAINT\", \"mode\": \"AMOUNT\", \"amount\": 50000}", "\"X\": \"@alice_x\"", "PUBLIC"));
            Thread.sleep(20); // last_activity_at 정렬 확인용으로 등록 시각을 확실히 벌림
            register(bob, profileJson("밥", "\"AFV\"",
                "{\"workType\": \"FULL_FINISH\", \"mode\": \"W2\"}", "\"INSTAGRAM\": \"bob_ig\"", "PUBLIC"));
            Thread.sleep(20);
            Long carol = memberService.syncOnLogin("1003", "carol_handle", "캐롤", null);
            register(carol, profileJson("캐롤(비공개)", "\"GUNPLA\"", "", "", "PRIVATE"));
        }

        @Test
        void 비공개_모델러는_목록에서_빠지고_최근_업데이트순이다() throws Exception {
            mockMvc.perform(get("/api/portfolio/modelers"))
                .andExpect(jsonPath("$[*].nickname", contains("밥", "앨리스")));
        }

        @Test
        void 장르_작업유형_의뢰상태로_거른다() throws Exception {
            mockMvc.perform(get("/api/portfolio/modelers").param("genre", "GUNPLA"))
                .andExpect(jsonPath("$[*].nickname", contains("앨리스")));
            mockMvc.perform(get("/api/portfolio/modelers").param("workType", "FULL_FINISH"))
                .andExpect(jsonPath("$[*].nickname", contains("밥")));
            mockMvc.perform(get("/api/portfolio/modelers").param("status", "PAUSED"))
                .andExpect(jsonPath("$", empty()));
        }

        @Test
        void 검색어는_닉네임과_연락처_아이디에_걸리고_앞의_골뱅이는_무시한다() throws Exception {
            mockMvc.perform(get("/api/portfolio/modelers").param("keyword", "앨리"))
                .andExpect(jsonPath("$[*].nickname", contains("앨리스")));
            mockMvc.perform(get("/api/portfolio/modelers").param("keyword", "@alice_x"))
                .andExpect(jsonPath("$[*].nickname", contains("앨리스")));
            mockMvc.perform(get("/api/portfolio/modelers").param("keyword", "@bob_ig"))
                .andExpect(jsonPath("$[*].nickname", contains("밥")));
        }

        @Test
        void 비공개_상세는_본인만_볼_수_있다() throws Exception {
            Long carolMember = memberService.syncOnLogin("1003", "carol_handle", "캐롤", null);
            Long carolModeler = registeredId(carolMember);

            mockMvc.perform(get("/api/portfolio/modelers/" + carolModeler).with(loginAs(alice)))
                .andExpect(status().isNotFound());
            mockMvc.perform(get("/api/portfolio/modelers/" + carolModeler).with(loginAs(carolMember)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mine").value(true));
        }

        @Test
        void 목록_카드에는_장르와_시작가가_담긴다() throws Exception {
            mockMvc.perform(get("/api/portfolio/modelers").param("keyword", "앨리스"))
                .andExpect(jsonPath("$[0].genres", containsInAnyOrder("GUNPLA", "DIORAMA")))
                .andExpect(jsonPath("$[0].priceItems[0].workType").value("BASIC_PAINT"))
                .andExpect(jsonPath("$[0].coverUrls", empty()));
        }
    }

    @Nested
    class 프로필_사진 {

        @Test
        void 업로드하면_member_경로의_공개_URL이_응답에_담긴다() throws Exception {
            register(alice, defaultProfile("앨리스"));
            R2Client r2Client = mock(R2Client.class);
            when(r2ClientProvider.getClient()).thenReturn(r2Client);
            when(r2ClientProvider.publicBaseUrl()).thenReturn("https://cdn.test");

            mockMvc.perform(multipart("/api/portfolio/me/modeler/avatar").file(pngFile()).with(loginAs(alice)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl", startsWith("https://cdn.test/member/" + alice + "/avatar-")))
                .andExpect(jsonPath("$.avatarUrl", endsWith(".jpg")));
            verify(r2Client).upload(argThat(key -> key.startsWith("member/" + alice + "/")), any(byte[].class), anyString());
        }

        @Test
        void 모델러_정보_등록_전에는_404() throws Exception {
            mockMvc.perform(multipart("/api/portfolio/me/modeler/avatar").file(pngFile()).with(loginAs(alice)).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("모델러 정보를 먼저 등록해 주세요."));
        }

        private MockMultipartFile pngFile() throws Exception {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(600, 300, BufferedImage.TYPE_INT_RGB), "png", out);
            return new MockMultipartFile("file", "me.png", "image/png", out.toByteArray());
        }
    }
}
