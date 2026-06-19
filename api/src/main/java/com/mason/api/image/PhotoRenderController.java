package com.mason.api.image;

import com.mason.api.post.SnsPlatform;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SNS 발행 시 image_url로 사용하는 공개 엔드포인트. Instagram/X 서버가 직접 호출하므로 인증이 없다.
 * /api/** 와 분리된 /image/** 경로를 써서 SecurityConfig의 공개 경로 규칙과 명확히 매칭한다.
 */
@RestController
@RequestMapping("/image/photos")
public class PhotoRenderController {

    private final PhotoRenderService photoRenderService;

    public PhotoRenderController(PhotoRenderService photoRenderService) {
        this.photoRenderService = photoRenderService;
    }

    @GetMapping(value = "/{photoId}", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] render(@PathVariable Long photoId, @RequestParam SnsPlatform platform) {
        return photoRenderService.render(photoId, platform);
    }
}