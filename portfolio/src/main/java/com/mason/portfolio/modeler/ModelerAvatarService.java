package com.mason.portfolio.modeler;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import javax.imageio.ImageIO;

import com.mason.core.r2.R2Client;
import com.mason.core.r2.R2ClientProvider;
import com.mason.portfolio.modeler.entity.Modeler;
import com.mason.portfolio.modeler.repository.ModelerRepository;

import jakarta.persistence.EntityNotFoundException;

import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * 모델러 프로필 사진: 정사각형으로 잘라 R2의 member/{memberId}/ 아래에 올리고, 이전 사진은 커밋 후 지운다.
 */
@Service
public class ModelerAvatarService {

    private static final Logger log = LoggerFactory.getLogger(ModelerAvatarService.class);
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final int SIZE = 400;

    private final ModelerRepository modelerRepository;
    private final R2ClientProvider r2ClientProvider;

    public ModelerAvatarService(ModelerRepository modelerRepository, R2ClientProvider r2ClientProvider) {
        this.modelerRepository = modelerRepository;
        this.r2ClientProvider = r2ClientProvider;
    }

    /**
     * 프로필 사진 변경. 모델러 정보 등록 후에만 가능 (등록 화면은 정보 저장 → 사진 업로드 순서로 호출).
     *
     * @return 새 객체 키
     */
    @Transactional
    public String change(Long memberId, MultipartFile file) {
        Modeler modeler = modelerRepository.findByMemberId(memberId)
            .orElseThrow(() -> new EntityNotFoundException("모델러 정보를 먼저 등록해 주세요."));
        byte[] jpeg = toSquareJpeg(file);
        String newKey = "member/%d/avatar-%s.jpg".formatted(memberId, UUID.randomUUID());
        String oldKey = modeler.getAvatarKey();

        try (R2Client r2 = r2ClientProvider.getClient()) {
            r2.upload(newKey, jpeg, "image/jpeg");
        }
        modeler.changeAvatar(newKey);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // 커밋되면 이전 사진을, 롤백되면 방금 올린 사진을 지운다 (DB가 가리키지 않는 파일만 정리)
                deleteQuietly(status == STATUS_COMMITTED ? oldKey : newKey);
            }
        });
        return newKey;
    }

    private byte[] toSquareJpeg(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("사진 파일을 골라 주세요.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("사진은 10MB까지 올릴 수 있어요.");
        }
        try (InputStream in = file.getInputStream()) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new IllegalArgumentException("이미지 파일만 올릴 수 있어요. (JPG·PNG·WEBP)");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(image)
                .crop(Positions.CENTER)
                .size(SIZE, SIZE)
                .imageType(BufferedImage.TYPE_INT_RGB) // PNG 투명 배경 등 알파 채널 제거 (JPEG는 알파 미지원)
                .outputFormat("jpg")
                .outputQuality(0.9)
                .toOutputStream(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalArgumentException("사진을 읽지 못했어요. 다른 파일로 시도해 주세요.", e);
        }
    }

    private void deleteQuietly(String key) {
        if (key == null) {
            return;
        }
        try (R2Client r2 = r2ClientProvider.getClient()) {
            r2.delete(key);
        } catch (RuntimeException e) {
            // 정리 실패는 사용자 동작에 영향 없음 (고아 파일만 남음)
            log.warn("R2 프로필 사진 정리 실패: key={}", key, e);
        }
    }
}
