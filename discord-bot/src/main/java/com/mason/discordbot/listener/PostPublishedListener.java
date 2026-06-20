package com.mason.discordbot.listener;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.mason.common.event.KafkaTopics;
import com.mason.common.event.PostPublished;
import com.mason.discordbot.connection.DiscordBotConnectionManager;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * api의 예약 발행 스케줄러가 보낸 {@link PostPublished}를 받아, 원본 메시지에
 * 발행 결과(성공 시 플랫폼 링크, 실패 시 관리자 호출)를 답글로 남긴다.
 */
@Component
public class PostPublishedListener {

    private static final Logger log = LoggerFactory.getLogger(PostPublishedListener.class);
    private static final int COLOR_SUCCESS = 0xFEE75C;
    private static final int COLOR_FAILURE = 0xED4245;

    private final DiscordBotConnectionManager connectionManager;
    private final PhotoUploadListener photoUploadListener;

    public PostPublishedListener(DiscordBotConnectionManager connectionManager, PhotoUploadListener photoUploadListener) {
        this.connectionManager = connectionManager;
        this.photoUploadListener = photoUploadListener;
    }

    @KafkaListener(topics = KafkaTopics.POST_PUBLISHED)
    public void onPostPublished(PostPublished event) {
        JDA jda = connectionManager.getCurrentJda();
        if (jda == null) {
            log.warn("discord-bot이 연결되어 있지 않아 발행 결과를 알리지 못했습니다. discordMessageId={}", event.discordMessageId());
            return;
        }

        String channelId = photoUploadListener.getWatchChannelId();
        if (channelId == null) {
            log.warn("감시 채널이 설정되어 있지 않아 발행 결과를 알리지 못했습니다. discordMessageId={}", event.discordMessageId());
            return;
        }

        MessageChannel channel = jda.getChannelById(MessageChannel.class, channelId);
        if (channel == null) {
            log.warn("채널을 찾지 못했습니다. channelId={}", channelId);
            return;
        }

        channel.retrieveMessageById(event.discordMessageId()).queue(
            originalMessage -> reply(originalMessage, event),
            failure -> log.warn("원본 메시지를 찾지 못했습니다. discordMessageId={}", event.discordMessageId())
        );
    }

    private void reply(Message originalMessage, PostPublished event) {
        if (event.success()) {
            replySuccess(originalMessage, event);
        } else {
            replyFailure(originalMessage, event);
        }
    }

    private void replySuccess(Message originalMessage, PostPublished event) {
        MessageEmbed embed = new EmbedBuilder()
            .setTitle("🚀  포스팅 완료!")
            .setDescription("<@" + event.authorDiscordId() + ">님의 작품이 SNS에 게시됐어요. 아래 링크에서 확인해보세요 ✨")
            .setColor(COLOR_SUCCESS)
            .setFooter("PostManager")
            .setTimestamp(Instant.now())
            .build();

        List<Button> buttons = new ArrayList<>();
        if (event.instagramPostUrl() != null) {
            buttons.add(Button.link(event.instagramPostUrl(), "📸  Instagram에서 보기"));
        }
        if (event.xPostUrl() != null) {
            buttons.add(Button.link(event.xPostUrl(), "✕  X에서 보기"));
        }

        var action = originalMessage.replyEmbeds(embed).setContent("<@" + event.authorDiscordId() + ">");
        if (!buttons.isEmpty()) {
            action = action.setActionRow(buttons);
        }
        action.queue();
    }

    private void replyFailure(Message originalMessage, PostPublished event) {
        String adminMention = event.adminDiscordId() != null ? "<@" + event.adminDiscordId() + ">" : "관리자";
        MessageEmbed embed = new EmbedBuilder()
            .setTitle("⚠️  포스팅 실패")
            .setDescription("발행 중 문제가 발생했어요. " + adminMention + "님의 확인이 필요합니다.")
            .setColor(COLOR_FAILURE)
            .setFooter("PostManager")
            .setTimestamp(Instant.now())
            .build();

        originalMessage.replyEmbeds(embed)
            .setContent("<@" + event.authorDiscordId() + "> " + adminMention)
            .queue();
    }
}