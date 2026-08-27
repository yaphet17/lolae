package io.lolae.api.messaging;

import java.util.List;

/**
 * Small shared helpers for composing {@link TeamMessage} section markdown, used by the agents that build
 * team messages (Briefing A5, Prep and cross-prospect signals A6). The Slack adapter maps this markdown
 * onto Block Kit; keeping the helpers in one place keeps briefing, prep, and signal formatting identical.
 */
public final class Markdown {

    private Markdown() {
    }

    /** A markdown link, or just the text when there is no URL. */
    public static String link(String text, String url) {
        return url == null || url.isBlank() ? text : "[" + text + "](" + url + ")";
    }

    /** A bulleted list, one {@code • } line per entry, no trailing newline. */
    public static String bullets(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append("• ").append(line).append('\n');
        }
        return sb.toString().stripTrailing();
    }

    /** The value, or an em dash when it is null/blank. */
    public static String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
