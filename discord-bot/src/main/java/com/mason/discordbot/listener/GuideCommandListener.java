package com.mason.discordbot.listener;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.utils.data.DataArray;
import net.dv8tion.jda.api.utils.data.DataObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * `/메이슨` 슬래시 커맨드에 안내 링크 목록을 일반(공개) 메시지로 답한다.
 * 링크는 web이 START/RESTART 커맨드에 실어 보낸 JSON(`[{"label","url","description"}]`)을 사용한다.
 */
@Component
public class GuideCommandListener extends ListenerAdapter {

    public static final String COMMAND_NAME = "메이슨";
    public static final String COMMAND_DESCRIPTION = "각종 안내 링크 보기";

    private static final Logger log = LoggerFactory.getLogger(GuideCommandListener.class);
    private static final int COLOR = 0xFEE75C;
    private static final int MAX_BUTTONS = 25; // 액션 로우 5개 × 5버튼

    private record GuideLink(String label, String url, String description) {
    }

    private final AtomicReference<List<GuideLink>> links = new AtomicReference<>(List.of());

    public void setGuideLinksJson(String json) {
        links.set(parse(json));
    }

    private List<GuideLink> parse(String json) {
        List<GuideLink> result = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return result;
        }
        try {
            DataArray array = DataArray.fromJson(json);
            for (int i = 0; i < array.length(); i++) {
                DataObject item = array.getObject(i);
                String label = item.getString("label", "").trim();
                String url = item.getString("url", "").trim();
                String description = item.getString("description", "").trim();
                if (label.isEmpty() || !(url.startsWith("http://") || url.startsWith("https://"))) {
                    log.warn("안내 링크 항목을 건너뜁니다(label 비었거나 url이 http(s)가 아님). index={}", i);
                    continue;
                }
                result.add(new GuideLink(label, url, description));
            }
        } catch (RuntimeException e) {
            log.error("discord.bot.guide.links JSON을 해석하지 못했습니다.", e);
            return new ArrayList<>();
        }
        return result;
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!COMMAND_NAME.equals(event.getName())) {
            return;
        }

        List<GuideLink> current = links.get();
        if (current.isEmpty()) {
            event.reply("아직 등록된 안내가 없어요.").setEphemeral(true).queue();
            return;
        }

        StringBuilder description = new StringBuilder();
        for (GuideLink link : current) {
            description.append("**[").append(link.label()).append("](").append(link.url()).append(")**");
            if (!link.description().isEmpty()) {
                description.append("\n").append(link.description());
            }
            description.append("\n\n");
        }

        MessageEmbed embed = new EmbedBuilder()
            .setTitle("📌  각종 링크 안내")
            .setDescription(description.toString().trim())
            .setColor(COLOR)
            .build();

        event.replyEmbeds(embed).queue();
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
