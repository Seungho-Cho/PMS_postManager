package com.mason.portfolio.common;

import com.mason.core.r2.R2ClientProvider;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Component;

/**
 * R2 객체 키 → 공개 URL. DB에는 키만 저장하고 응답할 때 r2.public-base-url과 조합한다.
 * 목록처럼 여러 건을 변환할 때는 {@link #baseUrl()}을 한 번만 읽어 {@link #of(String, String)}에 넘긴다 (건마다 설정 조회 방지).
 */
@Component
public class ImageUrls {

    private final R2ClientProvider r2ClientProvider;

    public ImageUrls(R2ClientProvider r2ClientProvider) {
        this.r2ClientProvider = r2ClientProvider;
    }

    /** R2 설정이 아직 없으면(로컬 초기 상태 등) null → 이미지 없이 보여준다 */
    public String baseUrl() {
        try {
            return r2ClientProvider.publicBaseUrl();
        } catch (EntityNotFoundException e) {
            return null;
        }
    }

    public static String of(String baseUrl, String key) {
        return key == null || baseUrl == null ? null : baseUrl + "/" + key;
    }
}
