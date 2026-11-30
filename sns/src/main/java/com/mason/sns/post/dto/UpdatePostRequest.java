package com.mason.sns.post.dto;

import com.mason.sns.post.entity.Post;

public record UpdatePostRequest(
    String title,
    String caption,
    String makerName,
    String makerInstagramId,
    String makerXId,
    Post.PostStatus status
) {
}