package com.mason.api.x;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/**
 * X(트위터) API v1.1/v2 호출에 필요한 OAuth 1.0a Authorization 헤더를 만든다.
 * 우리가 쓰는 두 엔드포인트(미디어 업로드의 multipart 바디, 트윗 생성의 JSON 바디)는
 * OAuth 1.0a 스펙상 서명 대상에서 제외되는 본문이라, 서명에는 oauth_* 파라미터만 들어간다.
 */
@Component
public class XOAuth1Signer {

    private static final String SIGNATURE_METHOD = "HMAC-SHA1";
    private static final String OAUTH_VERSION = "1.0";

    public String buildAuthorizationHeader(String httpMethod, String url, XCredentials credentials) {
        SortedMap<String, String> oauthParams = new TreeMap<>();
        oauthParams.put("oauth_consumer_key", credentials.apiKey());
        oauthParams.put("oauth_nonce", UUID.randomUUID().toString().replace("-", ""));
        oauthParams.put("oauth_signature_method", SIGNATURE_METHOD);
        oauthParams.put("oauth_timestamp", String.valueOf(System.currentTimeMillis() / 1000));
        oauthParams.put("oauth_token", credentials.accessToken());
        oauthParams.put("oauth_version", OAUTH_VERSION);

        String signature = sign(httpMethod, url, oauthParams, credentials);
        oauthParams.put("oauth_signature", signature);

        StringBuilder header = new StringBuilder("OAuth ");
        oauthParams.forEach((key, value) -> header.append(key).append("=\"").append(percentEncode(value)).append("\", "));
        header.setLength(header.length() - 2);
        return header.toString();
    }

    private String sign(String httpMethod, String url, SortedMap<String, String> params, XCredentials credentials) {
        String paramString = params.entrySet().stream()
            .map(entry -> percentEncode(entry.getKey()) + "=" + percentEncode(entry.getValue()))
            .reduce((a, b) -> a + "&" + b)
            .orElse("");

        String baseString = httpMethod.toUpperCase() + "&" + percentEncode(url) + "&" + percentEncode(paramString);
        String signingKey = percentEncode(credentials.apiKeySecret()) + "&" + percentEncode(credentials.accessTokenSecret());

        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(signingKey.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            byte[] signatureBytes = mac.doFinal(baseString.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signatureBytes);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("OAuth 1.0a 서명 생성에 실패했습니다.", e);
        }
    }

    private String percentEncode(String value) {
        StringBuilder result = new StringBuilder();
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (b & 0xFF);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                || c == '-' || c == '.' || c == '_' || c == '~') {
                result.append(c);
            } else {
                result.append('%').append(String.format("%02X", b & 0xFF));
            }
        }
        return result.toString();
    }
}