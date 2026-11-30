package com.mason.core.member.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 포털 공통 회원. Discord OAuth 로그인(길드 멤버 확인 통과) 시점에 생성되고, 로그인할 때마다 Discord 정보가 갱신된다.
 * 다른 기능 모듈(portfolio 등)은 이 엔티티를 직접 참조하지 않고 memberId로만 참조한다.
 */
@Entity
@Table(name = "members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discord_user_id", nullable = false, unique = true, length = 32)
    private String discordUserId;

    /** Discord 계정명 (@username) */
    @Column(name = "discord_username", length = 64)
    private String discordUsername;

    /** 길드 닉네임 (없으면 계정명). 화면 표시용 */
    @Column(name = "guild_nickname", length = 64)
    private String guildNickname;

    /** Discord 아바타 해시. URL은 cdn.discordapp.com/avatars/{discordUserId}/{avatarHash}.png */
    @Column(name = "avatar_hash", length = 64)
    private String avatarHash;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_login_at", nullable = false)
    private LocalDateTime lastLoginAt;

    public Member(String discordUserId, String discordUsername, String guildNickname, String avatarHash) {
        this.discordUserId = discordUserId;
        this.discordUsername = discordUsername;
        this.guildNickname = guildNickname;
        this.avatarHash = avatarHash;
        this.createdAt = LocalDateTime.now();
        this.lastLoginAt = this.createdAt;
    }

    /**
     * 로그인 시 Discord 쪽 최신 정보로 갱신한다.
     */
    public void updateOnLogin(String discordUsername, String guildNickname, String avatarHash) {
        this.discordUsername = discordUsername;
        this.guildNickname = guildNickname;
        this.avatarHash = avatarHash;
        this.lastLoginAt = LocalDateTime.now();
    }
}
