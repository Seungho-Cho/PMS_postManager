package com.mason.sns.post.dto;

/**
 * Instagram/X 각각의 수동/자동 발행 호출이 공통으로 쓰는 응답 모양.
 */
public record PublishOldestScheduledResponse(
    boolean attempted,
    Long postId,
    boolean success,
    String message
) {
}