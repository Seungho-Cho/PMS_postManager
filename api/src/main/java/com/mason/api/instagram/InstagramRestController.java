package com.mason.api.instagram;

import com.mason.api.instagram.dto.InstagramStatusResponse;
import com.mason.api.instagram.dto.PublishOldestScheduledResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/instagram")
public class InstagramRestController {

    private final InstagramKeyService instagramKeyService;
    private final InstagramPublishingService instagramPublishingService;

    public InstagramRestController(
        InstagramKeyService instagramKeyService,
        InstagramPublishingService instagramPublishingService
    ) {
        this.instagramKeyService = instagramKeyService;
        this.instagramPublishingService = instagramPublishingService;
    }

    @GetMapping("/status")
    public InstagramStatusResponse status() {
        return instagramKeyService.checkStatus();
    }

    @PostMapping("/refresh")
    public InstagramStatusResponse refresh() {
        return instagramKeyService.refresh();
    }

    @PostMapping("/publish-oldest-scheduled")
    public PublishOldestScheduledResponse publishOldestScheduled() {
        return instagramPublishingService.publishOldestScheduled();
    }
}