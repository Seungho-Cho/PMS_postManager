package com.mason.core.r2;

import com.mason.core.config.AppConfigService;

import org.springframework.stereotype.Component;

/**
 * DB({@link com.mason.core.config.entity.AppConfig})에 저장된 R2 자격증명으로 {@link R2Client}를 만든다.
 */
@Component
public class R2ClientProvider {

    private static final String ENDPOINT_KEY = "r2.endpoint";
    private static final String ACCESS_KEY_KEY = "r2.access-key";
    private static final String SECRET_KEY_KEY = "r2.secret-key";
    private static final String BUCKET_KEY = "r2.bucket";
    private static final String PUBLIC_BASE_URL_KEY = "r2.public-base-url";

    private final AppConfigService appConfigService;

    public R2ClientProvider(AppConfigService appConfigService) {
        this.appConfigService = appConfigService;
    }

    /**
     * 객체 키 → 공개 URL 변환용 기준 주소. 목록처럼 여러 건을 변환할 때는 한 번만 읽어서 쓴다 (매번 설정 조회 방지).
     * 설정이 아직 없으면 null (예외를 던지면 호출 측 트랜잭션이 rollback-only가 되므로 조회만 한다).
     */
    public String publicBaseUrl() {
        return appConfigService.findValue(PUBLIC_BASE_URL_KEY).orElse(null);
    }

    public R2Client getClient() {
        return new R2Client(
            appConfigService.findByKey(ENDPOINT_KEY).getValue(),
            appConfigService.findByKey(ACCESS_KEY_KEY).getValue(),
            appConfigService.findByKey(SECRET_KEY_KEY).getValue(),
            appConfigService.findByKey(BUCKET_KEY).getValue(),
            appConfigService.findByKey(PUBLIC_BASE_URL_KEY).getValue()
        );
    }
}