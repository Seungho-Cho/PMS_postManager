package com.mason.sns.x;

import com.mason.core.config.AppConfigService;

import org.springframework.stereotype.Service;

/**
 * {@code app_configs}에 저장된 X(트위터) OAuth 1.0a 자격증명을 읽어온다.
 * X access token은 Instagram과 달리 만료/갱신 개념이 없어(폐기되지 않는 한 유지) 별도 상태 점검이 필요 없다.
 */
@Service
public class XKeyService {

    private static final String API_KEY_CONFIG = "x.api.key";
    private static final String API_KEY_SECRET_CONFIG = "x.api.key.secret";
    private static final String ACCESS_TOKEN_CONFIG = "x.access.token";
    private static final String ACCESS_TOKEN_SECRET_CONFIG = "x.access.token.secret";

    private final AppConfigService appConfigService;

    public XKeyService(AppConfigService appConfigService) {
        this.appConfigService = appConfigService;
    }

    public XCredentials getCredentials() {
        return new XCredentials(
            appConfigService.findByKey(API_KEY_CONFIG).getValue(),
            appConfigService.findByKey(API_KEY_SECRET_CONFIG).getValue(),
            appConfigService.findByKey(ACCESS_TOKEN_CONFIG).getValue(),
            appConfigService.findByKey(ACCESS_TOKEN_SECRET_CONFIG).getValue()
        );
    }
}