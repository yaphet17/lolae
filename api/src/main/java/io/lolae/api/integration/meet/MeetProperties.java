package io.lolae.api.integration.meet;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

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
