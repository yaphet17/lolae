package io.lolae.api.messaging;

/** Port for the team chat; the Slack adapter lives in {@code integration/slack}, {@code log} is the default. */
public interface TeamMessenger {

    MessageRef post(String channel, TeamMessage message);

    /** True when this adapter only simulates the post, so callers can record the action as simulated. */
    default boolean simulated() {
        return false;
    }

    record MessageRef(String channel, String ref, String url) {
    }
}
