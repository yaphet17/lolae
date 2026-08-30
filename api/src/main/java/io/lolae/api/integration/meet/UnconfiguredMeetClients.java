package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.BadRequestException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.time.Instant;

/**
 * Default Meet clients when no live provider is selected ({@code lolae.meet.provider=noop}, local/test). The
 * connection beans still load, but any attempt to actually connect fails with a clear 400 instead of a
 * cryptic NPE. The live {@code google} adapters replace these when {@code provider=meet}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "noop", matchIfMissing = true)
public class UnconfiguredMeetClients {

    private static final String MESSAGE = "Google Meet is not configured on this server (lolae.meet.provider=noop)";

    @Bean
    GoogleOAuthClient googleOAuthClient() {
        return new GoogleOAuthClient() {
            @Override
            public OAuthTokens exchangeCode(String code) {
                throw new BadRequestException(MESSAGE);
            }

            @Override
            public String accessToken(String refreshToken) {
                throw new BadRequestException(MESSAGE);
            }
        };
    }

    @Bean
    WorkspaceEventsClient workspaceEventsClient() {
        return new WorkspaceEventsClient() {
            @Override
            public Subscription create(String accessToken, String targetResource, String topic,
                                       Duration ttl, Instant now) {
                throw new BadRequestException(MESSAGE);
            }

            @Override
            public Instant renew(String accessToken, String subscriptionName, Duration ttl, Instant now) {
                throw new BadRequestException(MESSAGE);
            }

            @Override
            public void delete(String accessToken, String subscriptionName) {
                throw new BadRequestException(MESSAGE);
            }
        };
    }
}
