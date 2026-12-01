package com.mason.sns.image;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import com.mason.sns.post.SnsPlatform;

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
    // Instagram 피드 게시물이 허용하는 비율 범위(4:5 ~ 1.91:1). 벗어나면 컨테이너 생성 자체가 거부됨.
    private static final double INSTAGRAM_MIN_RATIO = 0.8;
    private static final double INSTAGRAM_MAX_RATIO = 1.91;

    public byte[] resizeForPlatform(byte[] original, SnsPlatform platform) {
        int maxDimension = switch (platform) {
            case INSTAGRAM -> 1080;
            case X -> 1200;
        };

        try {
            BufferedImage resized = Thumbnails.of(new ByteArrayInputStream(original))
                .size(maxDimension, maxDimension)
                .asBufferedImage();

            if (platform == SnsPlatform.INSTAGRAM) {
                resized = padToInstagramAspectRatio(resized);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(resized)
                .scale(1)
                .outputFormat("jpg")
                .outputQuality(OUTPUT_QUALITY)
                .toOutputStream(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("이미지 리사이징에 실패했습니다.", e);
        }
    }

    /**
     * 크롭 대신 검은 배경 패딩으로 비율을 맞춰 원본 내용을 보존한다.
     */
    private BufferedImage padToInstagramAspectRatio(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        double ratio = (double) width / height;

        int paddedWidth = width;
        int paddedHeight = height;

        // 반올림하면 경계를 살짝 넘을 수 있어(예: 1080/round(565.4)=1.9115) 올림으로 항상 범위 안쪽을 보장
        if (ratio < INSTAGRAM_MIN_RATIO) {
            paddedWidth = (int) Math.ceil(height * INSTAGRAM_MIN_RATIO);
        } else if (ratio > INSTAGRAM_MAX_RATIO) {
            paddedHeight = (int) Math.ceil(width / INSTAGRAM_MAX_RATIO);
        } else {
            return image;
        }

        BufferedImage padded = new BufferedImage(paddedWidth, paddedHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = padded.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, paddedWidth, paddedHeight);
        g.drawImage(image, (paddedWidth - width) / 2, (paddedHeight - height) / 2, null);
        g.dispose();
        return padded;
    }
}
