package io.lolae.api.messaging;

/**
 * Domain-owned port for posting to the team's chat (DC-2). Shared by the Briefing (A5) and Prep (A6)
 * agents; the Slack adapter arrives in Phase 3. The {@code log} adapter is the default and is what
 * {@code DRY_RUN} binds.
 */
public interface TeamMessenger {

    /** Posts {@code text} to {@code channel} and returns a reference to the created message. */
    MessageRef post(String channel, String text);

    record MessageRef(String channel, String ref, String url) {
    }
}
