package com.mason.sns.post.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.mason.sns.post.entity.Post;

public record PostResponse(
    Long id,
    String discordMessageId,
    String authorDiscordId,
    String authorDiscordIcon,
    String authorDiscordNickname,
    String title,
    String caption,
    String makerName,
    String makerInstagramId,
    String makerXId,
    Post.PostStatus status,
    LocalDateTime postedAt,
    String instagramPostUrl,
    String xPostUrl,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    List<PhotoResponse> photos
) {

    public static PostResponse from(Post post) {
        return new PostResponse(
            post.getId(),
            post.getDiscordMessageId(),
            post.getAuthorDiscordId(),
            post.getAuthorDiscordIcon(),
            post.getAuthorDiscordNickname(),
            post.getTitle(),
            post.getCaption(),
            post.getMakerName(),
            post.getMakerInstagramId(),
            post.getMakerXId(),
            post.getStatus(),
            post.getPostedAt(),
            post.getInstagramPostUrl(),
            post.getXPostUrl(),
            post.getCreatedAt(),
            post.getUpdatedAt(),
            post.getPhotos().stream().map(PhotoResponse::from).toList()
        );
    }
}