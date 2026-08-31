package io.lolae.api.integration.meet;

import io.lolae.api.integration.meet.WorkspaceEventsClient.SubscriptionAlreadyExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * The Google Workspace Events adapter's request wiring, verified against a mocked HTTP server. The
 * subscription name is a full resource path ({@code subscriptions/{id}}), so it must be sent as a literal
 * path segment — expanding it through a {@code {var}} placeholder percent-encodes its slash to {@code %2F}
 * and Google 404s. This locks renew/delete to the un-encoded path and the 409 conflict parsing.
 */
class GoogleWorkspaceEventsClientTest {

    private static final String BASE = "https://workspaceevents.googleapis.com/v1";
    private static final String SUBSCRIPTION = "subscriptions/meet-users-6b9bcef1-3eae-44e7-b32e-be5f21e56dc1";

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private GoogleWorkspaceEventsClient client;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GoogleWorkspaceEventsClient(builder);
    }

    @Test
    void bean_constructsWithoutARestClientBuilderBean() {
        // The provider=meet adapter is inactive in the test profile, so the full context never wires it —
        // this guards the production path: Spring must pick the no-arg constructor and not require a
        // RestClient.Builder bean (which this app does not define — every adapter uses RestClient.builder()).
        new ApplicationContextRunner()
                .withPropertyValues("lolae.meet.provider=meet")
                .withBean(GoogleWorkspaceEventsClient.class)
                .run(context -> assertThat(context)
                        .hasNotFailed()
                        .hasSingleBean(GoogleWorkspaceEventsClient.class)
                        .doesNotHaveBean(RestClient.Builder.class));
    }

    @Test
    void renew_sendsSubscriptionNameAsLiteralPath_notEncoded() {
        server.expect(requestTo(BASE + "/" + SUBSCRIPTION + "?updateMask=ttl"))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess());

        Instant now = Instant.parse("2026-08-31T00:00:00Z");
        Instant expiry = client.renew("access-1", SUBSCRIPTION, Duration.ofDays(7), now);

        assertThat(expiry).isEqualTo(now.plus(Duration.ofDays(7)));
        server.verify();
    }

    @Test
    void delete_sendsSubscriptionNameAsLiteralPath_notEncoded() {
        server.expect(requestTo(BASE + "/" + SUBSCRIPTION))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess());

        client.delete("access-1", SUBSCRIPTION);

        server.verify();
    }

    @Test
    void delete_toleratesNotFound_asIdempotentNoOp() {
        server.expect(requestTo(BASE + "/" + SUBSCRIPTION))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));

        client.delete("access-1", SUBSCRIPTION);

        server.verify();
    }

    @Test
    void create_onConflict_surfacesExistingSubscriptionName() {
        String conflictBody = """
                {"error":{"code":409,"status":"ALREADY_EXISTS","details":[
                  {"@type":"type.googleapis.com/google.rpc.ErrorInfo",
                   "reason":"SUBSCRIPTION_ALREADY_EXISTS",
                   "metadata":{"current_subscription":"%s"}}]}}
                """.formatted(SUBSCRIPTION);
        server.expect(requestTo(BASE + "/subscriptions"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(org.springframework.http.HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON).body(conflictBody));

        assertThatThrownBy(() -> client.create("access-1", "//cloudidentity.googleapis.com/users/x",
                "projects/p/topics/t", Duration.ofDays(7), Instant.now()))
                .isInstanceOf(SubscriptionAlreadyExistsException.class)
                .satisfies(e -> assertThat(((SubscriptionAlreadyExistsException) e).subscriptionName())
                        .isEqualTo(SUBSCRIPTION));
        server.verify();
    }
}
