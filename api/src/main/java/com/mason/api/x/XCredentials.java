package com.mason.api.x;

/**
 * OAuth 1.0a 서명에 필요한 4개 값. {@code app_configs}(x.api.key, x.api.key.secret, x.access.token, x.access.token.secret)에 저장된다.
 */
public record XCredentials(String apiKey, String apiKeySecret, String accessToken, String accessTokenSecret) {
}
