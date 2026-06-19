package com.mason.api.instagram.dto;

public record PublishOldestScheduledResponse(
    boolean attempted,
    Long postId,
    boolean success,
    String message
) {
}