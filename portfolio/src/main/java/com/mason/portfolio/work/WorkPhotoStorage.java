package com.mason.portfolio.work;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;

import com.mason.core.r2.R2Client;
import com.mason.core.r2.R2ClientProvider;
import com.mason.portfolio.work.entity.WorkPhoto;

import net.coobird.thumbnailator.Thumbnails;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

/**
 * 작품 사진 저장: 업로드 파일 또는 디스코드/MMZ URL → 리사이즈(표시용 긴 변 2048 + 썸네일 600, 업스케일 없음) → R2.
 * 원본은 보관하지 않는다. 트랜잭션 안에서 호출해야 하며, 롤백되면 이번에 올린 파일을 지운다.
 */
@Component
public class WorkPhotoStorage {

    private static final Logger log = LoggerFactory.getLogger(WorkPhotoStorage.class);

    static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final int DISPLAY_SIZE = 2048;
    private static final int THUMB_SIZE = 600;

    /**
     * URL 가져오기 허용 호스트. 사용자가 준 URL을 서버가 요청하므로 임의 주소(내부망 등)로의 요청(SSRF)을 막기 위해 제한한다.
     */
    private static final Set<String> ALLOWED_HOSTS = Set.of("cdn.discordapp.com", "media.discordapp.net");
    private static final String ALLOWED_HOST_SUFFIX = "mmzone.co.kr";

    private final R2ClientProvider r2ClientProvider;
    // 리다이렉트를 따라가지 않음: 허용 호스트가 내부 주소로 돌려보내는 우회를 막기 위해
    private final RestClient restClient = RestClient.builder()
        .requestFactory(new JdkClientHttpRequestFactory(HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build()))
        .build();

    public WorkPhotoStorage(R2ClientProvider r2ClientProvider) {
        this.r2ClientProvider = r2ClientProvider;
    }

    public WorkPhoto storeFile(Long memberId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("빈 사진 파일이 있어요.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("사진은 장당 10MB까지 올릴 수 있어요.");
        }
        try (InputStream in = file.getInputStream()) {
            return store(memberId, readImage(in));
        } catch (IOException e) {
            throw new IllegalArgumentException("사진을 읽지 못했어요. 다른 파일로 시도해 주세요.", e);
        }
    }

    public WorkPhoto storeFromUrl(Long memberId, String url) {
        URI uri = validateUrl(url);
        byte[] bytes = restClient.get().uri(uri).exchange((request, response) -> {
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalArgumentException("사진을 가져오지 못했어요. 링크를 확인해 주세요.");
            }
            try (InputStream body = response.getBody()) {
                byte[] read = body.readNBytes((int) MAX_BYTES + 1); // 한도를 넘는 응답은 끝까지 읽지 않음
                if (read.length > MAX_BYTES) {
                    throw new IllegalArgumentException("가져올 사진이 10MB를 넘어요.");
                }
                return read;
            }
        });
        try {
            return store(memberId, readImage(new ByteArrayInputStream(bytes)));
        } catch (IOException e) {
            throw new IllegalArgumentException("가져온 파일이 이미지가 아니에요.", e);
        }
    }

    /** 커밋된 뒤 사진 파일을 지운다 (작품 수정으로 빠진 사진, 삭제된 작품의 사진) */
    public void deleteAfterCommit(Collection<WorkPhoto> photos) {
        List<String> keys = new ArrayList<>();
        photos.forEach(p -> {
            keys.add(p.getImageKey());
            keys.add(p.getThumbKey());
        });
        if (keys.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(keys);
            }
        });
    }

    static URI validateUrl(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("사진 링크 형식이 올바르지 않아요.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean allowedHost = ALLOWED_HOSTS.contains(host)
            || host.equals(ALLOWED_HOST_SUFFIX) || host.endsWith("." + ALLOWED_HOST_SUFFIX);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !allowedHost || uri.getUserInfo() != null || uri.getPort() != -1) {
            throw new IllegalArgumentException("디스코드나 MMZ 사진 링크만 가져올 수 있어요.");
        }
        return uri;
    }

    private BufferedImage readImage(InputStream in) throws IOException {
        BufferedImage image = ImageIO.read(in);
        if (image == null) {
            throw new IllegalArgumentException("이미지 파일만 올릴 수 있어요. (JPG·PNG·WEBP)");
        }
        return image;
    }

    private WorkPhoto store(Long memberId, BufferedImage image) throws IOException {
        String base = "member/%d/works/%s".formatted(memberId, UUID.randomUUID());
        String imageKey = base + ".jpg";
        String thumbKey = base + "-thumb.jpg";
        byte[] display = resize(image, DISPLAY_SIZE, 0.9);
        byte[] thumb = resize(image, THUMB_SIZE, 0.85);

        try (R2Client r2 = r2ClientProvider.getClient()) {
            r2.upload(imageKey, display, "image/jpeg");
            r2.upload(thumbKey, thumb, "image/jpeg");
        }
        // 롤백되면 이번에 올린 파일은 DB가 가리키지 않는 고아가 되므로 지운다
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteQuietly(List.of(imageKey, thumbKey));
                }
            }
        });
        return new WorkPhoto(imageKey, thumbKey);
    }

    /** 긴 변이 maxSize를 넘을 때만 줄인다 (업스케일 없음). JPEG라 알파 채널은 제거 */
    private static byte[] resize(BufferedImage image, int maxSize, double quality) throws IOException {
        double ratio = Math.min(1.0, (double) maxSize / Math.max(image.getWidth(), image.getHeight()));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Thumbnails.of(image)
            .scale(ratio)
            .imageType(BufferedImage.TYPE_INT_RGB)
            .outputFormat("jpg")
            .outputQuality(quality)
            .toOutputStream(out);
        return out.toByteArray();
    }

    private void deleteQuietly(List<String> keys) {
        try (R2Client r2 = r2ClientProvider.getClient()) {
            keys.forEach(r2::delete);
        } catch (RuntimeException e) {
            log.warn("R2 작품 사진 정리 실패: keys={}", keys, e);
        }
    }
}
