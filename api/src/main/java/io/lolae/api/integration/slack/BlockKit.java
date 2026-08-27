package io.lolae.api.integration.slack;

import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Divider;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Renders the vendor-neutral {@link TeamMessage} to Slack Block Kit JSON. Kept inside
 * {@code integration/slack} so Block Kit shape never leaks past the adapter (DC-2). Markdown links
 * ({@code [text](url)}) are rewritten to Slack's {@code <url|text>} mrkdwn form.
 */
final class BlockKit {

    private static final int HEADER_MAX = 150;
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\(([^)]+)\\)");

    private BlockKit() {
    }

    static List<Map<String, Object>> render(TeamMessage message) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        for (Block block : message.blocks()) {
            switch (block) {
                case Header header -> blocks.add(Map.of("type", "header",
                        "text", Map.of("type", "plain_text", "text", truncate(header.text()), "emoji", true)));
                case Section section -> blocks.add(Map.of("type", "section",
                        "text", Map.of("type", "mrkdwn", "text", mrkdwn(section.markdown()))));
                case Context context -> blocks.add(Map.of("type", "context",
                        "elements", List.of(Map.of("type", "mrkdwn", "text", mrkdwn(context.text())))));
                case Divider ignored -> blocks.add(Map.of("type", "divider"));
            }
        }
        return blocks;
    }

    private static String mrkdwn(String markdown) {
        return LINK.matcher(markdown == null ? "" : markdown).replaceAll("<$2|$1>");
    }

    private static String truncate(String text) {
        String value = text == null ? "" : text;
        return value.length() <= HEADER_MAX ? value : value.substring(0, HEADER_MAX - 1) + "…";
    }
}
