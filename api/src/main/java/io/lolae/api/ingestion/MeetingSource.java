package io.lolae.api.ingestion;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Domain-owned port for pulling a finished transcript from an external meeting system (DC-2). The Google
 * Meet adapter resolves the connection that delivered the event ({@code subscriptionName} → the owning
 * user/tenant), mints that user's access token, and fetches the conference record, transcript, and
 * calendar attendees behind this interface; the {@code noop} adapter is the default and resolves nothing.
 * Vendor types never cross this boundary.
 */
public interface MeetingSource {

    /**
     * Fetches the transcript and meeting details for a source event. {@code subscriptionName} is the
     * Workspace Events subscription that delivered it (routes to the owning connection); {@code eventRef}
     * is the transcript resource reference.
     */
    Optional<FetchedTranscript> fetch(String subscriptionName, String eventRef);

    /**
     * A finished meeting: the tenant (connection owner) it belongs to, the conference-record id
     * (idempotency key, FR-1.6), the transcript text, the external attendee email domains (prospect
     * resolution, FR-1.7), the attendee emails (shown in the pending-mapping queue), and when it occurred.
     */
    record FetchedTranscript(String tenantId, String conferenceId, String content, Set<String> attendeeDomains,
                             List<String> attendeeEmails, Instant occurredAt) {
    }
}
