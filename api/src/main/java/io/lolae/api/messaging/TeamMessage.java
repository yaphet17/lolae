package io.lolae.api.messaging;

import java.util.List;

public record TeamMessage(String fallbackText, List<Block> blocks) {

    public TeamMessage {
        blocks = blocks == null ? List.of() : List.copyOf(blocks);
    }

    public sealed interface Block permits Header, Section, Context, Divider {
    }

    public record Header(String text) implements Block {
    }

    public record Section(String markdown) implements Block {
    }

    public record Context(String text) implements Block {
    }

    public record Divider() implements Block {
    }
}
