package com.mason.portfolio.discord;

import java.util.List;

import com.mason.core.member.CurrentMemberId;
import com.mason.portfolio.discord.dto.DiscordPostDetail;
import com.mason.portfolio.discord.dto.DiscordPostSummary;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 작품 등록 화면의 "디스코드에서 가져오기". /api/portfolio/me/** 라 로그인 필요 */
@RestController
@RequestMapping("/api/portfolio/me/discord-posts")
public class DiscordImportRestController {

    private final DiscordImportService discordImportService;

    public DiscordImportRestController(DiscordImportService discordImportService) {
        this.discordImportService = discordImportService;
    }

    @GetMapping
    public List<DiscordPostSummary> listMine(@CurrentMemberId Long memberId) {
        return discordImportService.listMyPosts(memberId);
    }

    @GetMapping("/{threadId}")
    public DiscordPostDetail get(@CurrentMemberId Long memberId, @PathVariable String threadId) {
        return discordImportService.getMyPost(memberId, threadId);
    }
}
