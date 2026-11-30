package com.mason.core.member;

import java.util.Optional;

import com.mason.core.member.entity.Member;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByDiscordUserId(String discordUserId);
}
