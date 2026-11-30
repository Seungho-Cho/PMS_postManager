package com.mason.core.member;

import java.util.Optional;

import com.mason.core.member.entity.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class MemberService {

    private final MemberRepository memberRepository;

    public MemberService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    /**
     * 로그인 시점에 회원을 생성하거나(최초 로그인) Discord 정보를 갱신하고 memberId를 돌려준다.
     *
     * 메서드 전체를 하나의 트랜잭션으로 묶지 않는다: 같은 사람이 동시에 두 번 로그인해 INSERT가 겹치면
     * discord_user_id unique 제약 위반이 나는데, 한 트랜잭션 안이면 그 시점에 롤백 전용이 되어 재조회로 복구할 수 없어서.
     * 리포지토리 호출마다 각자 트랜잭션으로 처리한다.
     */
    public Long syncOnLogin(String discordUserId, String discordUsername, String guildNickname, String avatarHash) {
        Member member = memberRepository.findByDiscordUserId(discordUserId)
            .orElseGet(() -> createOrFind(discordUserId, discordUsername, guildNickname, avatarHash));
        member.updateOnLogin(discordUsername, guildNickname, avatarHash);
        return memberRepository.save(member).getId();
    }

    public Optional<Member> findById(Long memberId) {
        return memberRepository.findById(memberId);
    }

    private Member createOrFind(String discordUserId, String discordUsername, String guildNickname, String avatarHash) {
        try {
            return memberRepository.saveAndFlush(new Member(discordUserId, discordUsername, guildNickname, avatarHash));
        } catch (DataIntegrityViolationException e) {
            // 동시 로그인으로 다른 요청이 먼저 생성함
            return memberRepository.findByDiscordUserId(discordUserId).orElseThrow(() -> e);
        }
    }
}
