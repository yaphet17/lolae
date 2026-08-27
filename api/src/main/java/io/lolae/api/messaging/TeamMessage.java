package io.lolae.api.messaging;

import java.util.List;

/**
 * Vendor-neutral briefing message (DC-2): the Briefing (A5) and Prep (A6) agents build this; the Slack
 * adapter renders it to Block Kit and the log adapter renders it to text. Slack-specific block JSON
 * never leaks past {@code integration/slack}. {@code fallbackText} is the plain-text summary shown in
 * notifications and by clients that cannot render blocks.
 */
public record TeamMessage(String fallbackText, List<Block> blocks) {

    public TeamMessage {
        blocks = blocks == null ? List.of() : List.copyOf(blocks);
    }

    /** A renderable unit of the message. Adapters map each variant onto their own layout primitives. */
    public sealed interface Block permits Header, Section, Context, Divider {
    }

    /** A prominent title line (Slack {@code header}). */
    public record Header(String text) implements Block {
    }

    /** A body block of markdown text (Slack {@code section} with {@code mrkdwn}). */
    public record Section(String markdown) implements Block {
    }

    /** Small, secondary context text (Slack {@code context}). */
    public record Context(String text) implements Block {
    }

    /** A visual separator (Slack {@code divider}). */
    public record Divider() implements Block {
    }
}
