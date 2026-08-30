package io.lolae.api.integration.meet;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Periodically renews Meet subscriptions nearing expiry (FR-1.2). Present only when the live Meet provider
 * is selected, so scheduling stays off in local/test; the renewal logic itself is verified directly against
 * {@link MeetConnectionService} in a clock-driven test.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "meet")
public class MeetSubscriptionScheduler {

    private final MeetConnectionService connectionService;

    public MeetSubscriptionScheduler(MeetConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @Scheduled(fixedDelayString = "${lolae.meet.renewal-check-interval:PT6H}", initialDelayString = "PT1M")
    public void sweep() {
        connectionService.renewExpiring();
    }
}
