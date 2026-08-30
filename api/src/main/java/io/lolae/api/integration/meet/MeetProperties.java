package io.lolae.api.integration.meet;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/**
 * Google Meet SaaS wiring (bound only when {@code lolae.meet.provider=meet}). Each app user connects their
 * own Google account via OAuth; we store their refresh token and create a Workspace Events subscription for
 * their meetings that delivers {@code fileGenerated} events to {@code notificationTopic} (a Pub/Sub topic),
 * consumed on {@code eventsSubscription}. Renewal (FR-1.2) extends each subscription {@code subscriptionTtl}
 * out and runs when it is within {@code renewalLeadTime} of expiry.
 *
 * <p>Secrets ({@code oauthClientSecret}, {@code tokenEncryptionKey}) carry no default — the OAuth/token
 * services fail fast at construction if a required field is blank, so a misconfigured live provider never
 * silently no-ops. In local/test the provider is {@code noop} and these stay empty.
 */
@ConfigurationProperties(prefix = "lolae.meet")
public record MeetProperties(
        @DefaultValue("noop") String provider,
        @DefaultValue("meet.events") String eventsTopic,
        @DefaultValue("meet.events.sub") String eventsSubscription,
        String notificationTopic,
        @DefaultValue("https://accounts.google.com/o/oauth2/v2/auth") String authorizeUri,
        @DefaultValue("https://oauth2.googleapis.com/token") String tokenUri,
        String oauthClientId,
        String oauthClientSecret,
        String redirectUri,
        @DefaultValue("openid,email,"
                + "https://www.googleapis.com/auth/meetings.space.readonly,"
                + "https://www.googleapis.com/auth/drive.readonly,"
                + "https://www.googleapis.com/auth/calendar.events.readonly") List<String> scopes,
        String tokenEncryptionKey,
        String targetResource,
        @DefaultValue("/settings") String postConnectRedirect,
        String meetApiBaseUrl,
        String calendarApiBaseUrl,
        @DefaultValue("P7D") Duration subscriptionTtl,
        @DefaultValue("P1D") Duration renewalLeadTime
) {

    public MeetProperties {
        meetApiBaseUrl = blankToDefault(meetApiBaseUrl, "https://meet.googleapis.com/v2");
        calendarApiBaseUrl = blankToDefault(calendarApiBaseUrl, "https://www.googleapis.com/calendar/v3");
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
