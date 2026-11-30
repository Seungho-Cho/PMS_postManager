package com.mason.web.portfolio;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import com.mason.core.r2.R2Client;
import com.mason.core.r2.R2ClientProvider;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 포트폴리오 API 통합 테스트 공통 설정: 실제 Postgres(Testcontainers) + MockMvc + 로그인 흉내 + R2 가짜.
 * 테스트 클래스들이 같은 설정을 쓰므로 Spring 컨텍스트와 컨테이너가 재사용된다.
 * 각 테스트는 트랜잭션 롤백으로 격리된다 (MockMvc는 같은 스레드라 테스트 트랜잭션을 공유).
 */
@SpringBootTest(properties = {
    // application.yml이 요구하는 환경변수 (실제 접속 정보는 @ServiceConnection이 대체)
    "DB_HOST=unused", "DB_NAME=unused", "DB_USERNAME=unused", "DB_PASSWORD=unused",
    "APP_BASE_URL=http://localhost", "DISCORD_CLIENT_ID=test", "DISCORD_CLIENT_SECRET=test", "DISCORD_GUILD_ID=1",
    "spring.kafka.listener.auto-startup=false",
})
@AutoConfigureMockMvc
@Transactional
abstract class PortfolioIntegrationTestBase {

    /**
     * JVM 전체에서 한 번만 띄우는 싱글톤 컨테이너 (종료는 Testcontainers가 JVM 종료 시 처리).
     * {@code @Testcontainers}+{@code @Container}를 쓰면 테스트 클래스마다 컨테이너가 내려가는데,
     * Spring 컨텍스트는 클래스 간에 캐시·공유되므로 두 번째 클래스가 이미 내려간 컨테이너에 접속하려다 실패한다.
     */
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    static {
        postgres.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    /** R2는 외부 서비스라 가짜로 대체 */
    @MockitoBean
    protected R2ClientProvider r2ClientProvider;

    protected R2Client r2Client;

    @BeforeEach
    void stubR2() {
        r2Client = mock(R2Client.class);
        when(r2ClientProvider.getClient()).thenReturn(r2Client);
        when(r2ClientProvider.publicBaseUrl()).thenReturn("https://cdn.test");
    }

    protected static RequestPostProcessor loginAs(Long memberId) {
        return oauth2Login().attributes(a -> a.put("memberId", memberId));
    }

    protected static MockMultipartFile image(String partName, int width, int height) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return new MockMultipartFile(partName, "photo.png", "image/png", out.toByteArray());
    }
}
