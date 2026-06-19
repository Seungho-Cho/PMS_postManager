package com.mason.api.image;

import com.mason.api.post.PhotoRepository;
import com.mason.api.post.SnsPlatform;
import com.mason.api.post.entity.Photo;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * R2 원본을 그 자리에서 플랫폼별 권장 사이즈로 리사이징해 내려준다.
 * 발행 시 IG/X에 넘기는 image_url이 이 엔드포인트를 가리키므로,
 * 리사이징 결과를 따로 저장하지 않고 매 요청마다 즉석에서 계산한다.
 */
@Service
public class PhotoRenderService {

    private final PhotoRepository photoRepository;
    private final ImageResizer imageResizer;
    private final RestClient restClient = RestClient.create();

    public PhotoRenderService(PhotoRepository photoRepository, ImageResizer imageResizer) {
        this.photoRepository = photoRepository;
        this.imageResizer = imageResizer;
    }

    public byte[] render(Long photoId, SnsPlatform platform) {
        Photo photo = photoRepository.findById(photoId)
            .orElseThrow(() -> new EntityNotFoundException(String.valueOf(photoId)));
        byte[] original = restClient.get().uri(photo.getOriginalUrl()).retrieve().body(byte[].class);
        return imageResizer.resizeForPlatform(original, platform);
    }
}