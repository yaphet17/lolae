package io.lolae.api.integration.connection;

import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.common.jpa.JsonMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The generic connection store (Phase 3): secrets round-trip through encryption and are never stored in
 * plaintext; USER- and ACCOUNT-scoped connections are kept separate; and two members of one account each
 * get their own user-scoped connection of the same type.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class ConnectionServiceTest {

    @Autowired
    private ConnectionService connections;

    @Test
    void userConnectionRoundTripsAndEncryptsSecretsAtRest() {
        UUID account = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        JsonMap config = new JsonMap().and("baseUrl", "https://acme.atlassian.net").and("projectKey", "ACME");

        Connection saved = connections.upsertUserConnection(account, user, user, ConnectionType.JIRA,
                config, Map.of("apiToken", "s3cret-token"));

        // The persisted credentials blob is ciphertext, not the plaintext secret.
        assertThat(saved.getCredentials()).isNotNull().doesNotContain("s3cret-token");

        Connection found = connections.findUserConnection(account, user, ConnectionType.JIRA).orElseThrow();
        assertThat(found.getConfig().get("baseUrl")).isEqualTo("https://acme.atlassian.net");
        assertThat(connections.secrets(found)).containsEntry("apiToken", "s3cret-token");
    }

    @Test
    void upsertReplacesTheExistingConnectionForTheSameOwnerAndType() {
        UUID account = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        connections.upsertUserConnection(account, user, user, ConnectionType.JIRA,
                new JsonMap().and("projectKey", "OLD"), Map.of("apiToken", "old"));
        connections.upsertUserConnection(account, user, user, ConnectionType.JIRA,
                new JsonMap().and("projectKey", "NEW"), Map.of("apiToken", "new"));

        Connection found = connections.findUserConnection(account, user, ConnectionType.JIRA).orElseThrow();
        assertThat(found.getConfig().get("projectKey")).isEqualTo("NEW");
        assertThat(connections.secrets(found)).containsEntry("apiToken", "new");
    }

    @Test
    void accountAndUserScopesAreSeparate() {
        UUID account = UUID.randomUUID();
        UUID user = UUID.randomUUID();

        connections.upsertAccountConnection(account, user, ConnectionType.SLACK,
                new JsonMap().and("defaultChannel", "#briefings"), Map.of("botToken", "xoxb"));

        // The account-scoped Slack connection is not a user-scoped one, and vice versa.
        assertThat(connections.findAccountConnection(account, ConnectionType.SLACK)).isPresent();
        assertThat(connections.findUserConnection(account, user, ConnectionType.SLACK)).isEmpty();
    }

    @Test
    void twoMembersOfAnAccountGetSeparateUserConnections() {
        UUID account = UUID.randomUUID();
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();

        connections.upsertUserConnection(account, alice, alice, ConnectionType.JIRA,
                new JsonMap().and("projectKey", "ALICE"), Map.of("apiToken", "a"));
        connections.upsertUserConnection(account, bob, bob, ConnectionType.JIRA,
                new JsonMap().and("projectKey", "BOB"), Map.of("apiToken", "b"));

        assertThat(connections.findUserConnection(account, alice, ConnectionType.JIRA).orElseThrow()
                .getConfig().get("projectKey")).isEqualTo("ALICE");
        assertThat(connections.findUserConnection(account, bob, ConnectionType.JIRA).orElseThrow()
                .getConfig().get("projectKey")).isEqualTo("BOB");
    }
}
