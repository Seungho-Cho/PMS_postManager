package com.mason.sns.post;

import java.util.List;
import java.util.Optional;

import com.mason.sns.post.entity.Post;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findAllByOrderByCreatedAtDesc();

    boolean existsByDiscordMessageId(String discordMessageId);

    Optional<Post> findFirstByStatusOrderByCreatedAtAsc(Post.PostStatus status);
}