package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.ingestion.MeetingSource;
import io.lolae.api.integration.connection.Connection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Google Meet adapter for the {@link MeetingSource} port (FR-1.1). Routes an event to the owning connection
 * ({@code subscriptionName} → tenant), mints that user's access token, then fetches the transcript entries
 * (content), the conference record (id + start time), and the meeting's calendar event (external attendee
 * domains → prospect resolution). All Meet/Calendar specifics stay in this package (DC-2). Active only when
 * {@code lolae.meet.provider=meet}; local/test use the {@code noop} source and never touch the network.
 *
 * <p>Live boundary (blocked on OAuth/Workspace verification): the Meet transcript/conference shapes and the
 * conference-record → calendar-event correlation follow the Meet + Calendar API docs but are unverified
 * against a live tenant. When an external domain cannot be determined the run is held in pending-mapping
 * (US-3) rather than guessed, so an empty domain set is a valid outcome.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "meet")
public class GoogleMeetMeetingSource implements MeetingSource {

    private static final Logger log = LoggerFactory.getLogger(GoogleMeetMeetingSource.class);

    private final MeetConnectionService connections;
    private final MeetCredentialProvider credentials;
    private final RestClient meet;
    private final RestClient calendar;

    public GoogleMeetMeetingSource(MeetProperties properties, MeetConnectionService connections,
                                   MeetCredentialProvider credentials) {
        this.connections = connections;
        this.credentials = credentials;
        this.meet = RestClient.builder().baseUrl(properties.meetApiBaseUrl())
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE).build();
        this.calendar = RestClient.builder().baseUrl(properties.calendarApiBaseUrl())
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE).build();
    }

    @Override
    public Optional<FetchedTranscript> fetch(String subscriptionName, String transcriptRef) {
        Optional<Connection> connection = connections.findBySubscription(subscriptionName);
        if (connection.isEmpty()) {
            log.warn("Meet event for unknown subscription {} — no connection to route to", subscriptionName);
            return Optional.empty();
        }
        Connection owner = connection.get();
        String token = credentials.accessTokenFor(owner);

        String conferenceId = conferenceIdOf(transcriptRef);
        if (conferenceId == null) {
            log.warn("Meet transcript ref not understood: {}", transcriptRef);
            return Optional.empty();
        }
        String content = fetchContent(transcriptRef, token);
        if (content.isBlank()) {
            return Optional.empty();
        }
        JsonNode conference = get(meet, "/conferenceRecords/" + conferenceId, token);
        Instant occurredAt = parseInstant(conference.path("startTime").asString(null));

        List<String> attendeeEmails = calendarAttendees(owner, conference, occurredAt, token);
        Set<String> domains = AttendeeDomains.external(attendeeEmails, MeetConnections.googleEmail(owner));
        return Optional.of(new FetchedTranscript(owner.getAccountId(), owner.getUserId(),
                conferenceId, content, domains, attendeeEmails, occurredAt));
    }

    private String fetchContent(String transcriptRef, String token) {
        StringBuilder body = new StringBuilder();
        String pageToken = null;
        do {
            String uri = "/" + transcriptRef + "/entries" + (pageToken == null ? "" : "?pageToken=" + pageToken);
            JsonNode page = get(meet, uri, token);
            for (JsonNode entry : page.path("transcriptEntries")) {
                String text = entry.path("text").asString("");
                if (!text.isBlank()) {
                    body.append(text).append('\n');
                }
            }
            pageToken = page.path("nextPageToken").asString(null);
        } while (pageToken != null);
        return body.toString().strip();
    }

    /**
     * The meeting's calendar-event attendees. Correlates the conference record to a calendar event by
     * scanning the user's events around the meeting time for one whose Meet code matches, then returns the
     * attendee emails. Empty on any gap — the run then lands in pending-mapping (US-3).
     */
    private List<String> calendarAttendees(Connection owner, JsonNode conference, Instant occurredAt,
                                            String token) {
        List<String> emails = new ArrayList<>();
        if (occurredAt == null) {
            return emails;
        }
        String meetingCode = conference.path("space").asString("");
        String window = "?singleEvents=true"
                + "&timeMin=" + occurredAt.minus(2, ChronoUnit.HOURS)
                + "&timeMax=" + occurredAt.plus(6, ChronoUnit.HOURS);
        JsonNode events = get(calendar, "/calendars/primary/events" + window, token);
        for (JsonNode event : events.path("items")) {
            if (matchesMeeting(event, meetingCode)) {
                for (JsonNode attendee : event.path("attendees")) {
                    String email = attendee.path("email").asString("");
                    if (email.contains("@")) {
                        emails.add(email);
                    }
                }
                break;
            }
        }
        return emails;
    }

    private boolean matchesMeeting(JsonNode event, String meetingCode) {
        String hangoutLink = event.path("hangoutLink").asString("");
        if (!meetingCode.isBlank() && hangoutLink.contains(meetingCode)) {
            return true;
        }
        for (JsonNode entryPoint : event.path("conferenceData").path("entryPoints")) {
            if (entryPoint.path("uri").asString("").contains(meetingCode) && !meetingCode.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private JsonNode get(RestClient client, String uri, String token) {
        JsonNode response = client.get()
                .uri(uri)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .body(JsonNode.class);
        if (response == null) {
            throw new LolaeException("Google API returned empty body for " + uri);
        }
        return response;
    }

    /** {@code conferenceRecords/{id}/transcripts/{t}} → {@code {id}}. */
    private String conferenceIdOf(String transcriptRef) {
        if (transcriptRef == null) {
            return null;
        }
        String[] parts = transcriptRef.split("/");
        for (int i = 0; i + 1 < parts.length; i++) {
            if ("conferenceRecords".equals(parts[i])) {
                return parts[i + 1];
            }
        }
        return null;
    }

    private Instant parseInstant(String value) {
        try {
            return value == null ? null : Instant.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
