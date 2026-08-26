package io.lolae.api.ingestion;

import java.util.Optional;

/**
 * Domain-owned port for pulling a finished transcript from an external meeting system (DC-2). The
 * Google Meet adapter (Workspace Events → transcript fetch) arrives in Phase 6; the {@code noop}
 * adapter is the default and resolves nothing.
 */
public interface MeetingSource {

    /** Fetches the transcript for a source event (e.g. a Meet conference record), if resolvable. */
    Optional<FetchedTranscript> fetch(String eventRef);

    record FetchedTranscript(String externalId, String content) {
    }
}
