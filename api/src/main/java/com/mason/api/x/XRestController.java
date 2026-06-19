package com.mason.api.x;

import com.mason.api.post.dto.PublishOldestScheduledResponse;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/x")
public class XRestController {

    private final XPublishingService xPublishingService;

    public XRestController(XPublishingService xPublishingService) {
        this.xPublishingService = xPublishingService;
    }

    @PostMapping("/publish-oldest-scheduled")
    public PublishOldestScheduledResponse publishOldestScheduled() {
        return xPublishingService.publishOldestScheduled();
    }
}