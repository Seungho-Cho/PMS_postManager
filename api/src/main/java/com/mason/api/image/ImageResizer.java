package com.mason.api.image;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import com.mason.api.post.SnsPlatform;

import net.coobird.thumbnailator.Thumbnails;

import org.springframework.stereotype.Component;

/**
 * SNS 플랫폼별로 권장 해상도에 맞춰 이미지를 리사이징한다.
 * 원본을 그대로 발행하면 플랫폼이 자체적으로 재압축하면서 화질 손실이 커지므로,
 * 발행 전에 권장 사이즈/고품질로 한 번 정리해서 넘긴다.
 */
@Component
public class ImageResizer {

    private static final double OUTPUT_QUALITY = 0.92;

    public byte[] resizeForPlatform(byte[] original, SnsPlatform platform) {
        int maxDimension = switch (platform) {
            case INSTAGRAM -> 1080;
            case X -> 1200;
        };

        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(new ByteArrayInputStream(original))
                .size(maxDimension, maxDimension)
                .outputFormat("jpg")
                .outputQuality(OUTPUT_QUALITY)
                .toOutputStream(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("이미지 리사이징에 실패했습니다.", e);
        }
    }
}