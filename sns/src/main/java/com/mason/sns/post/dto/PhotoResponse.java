package com.mason.sns.post.dto;

import com.mason.sns.post.entity.Photo;

public record PhotoResponse(Long id, String originalUrl, String thumbnailUrl) {

    public static PhotoResponse from(Photo photo) {
        return new PhotoResponse(photo.getId(), photo.getOriginalUrl(), photo.getThumbnailUrl());
    }
}