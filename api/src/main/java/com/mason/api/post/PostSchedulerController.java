package com.mason.api.post;

import com.mason.api.post.dto.PublishOldestScheduledResponse;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/posts/schedule")
public class PostSchedulerController {

    private final PostPublishService postPublishService;

    public PostSchedulerController(PostPublishService postPublishService) {
        this.postPublishService = postPublishService;
    }

    /**
     * 오늘 이미 자동으로 실행됐었는지와 무관하게 즉시 강제 실행한다.
     */
    @PostMapping("/force-run")
    public PublishOldestScheduledResponse forceRun() {
        return postPublishService.publishOldestScheduledPost();
    }
}