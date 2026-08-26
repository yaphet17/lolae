package io.lolae.api;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.storage.Storage;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Test infrastructure: a pgvector-enabled Postgres via Testcontainers, and mocked GCS/Pub/Sub
 * boundaries so tests never reach a real Google Cloud project (the GCP autoconfigurations are
 * excluded in the {@code test} profile).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer pgvectorContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16")
                .asCompatibleSubstituteFor("postgres"));
    }

    @Bean
    Storage storage() {
        return Mockito.mock(Storage.class);
    }

    @Bean
    PubSubTemplate pubSubTemplate() {
        return Mockito.mock(PubSubTemplate.class);
    }
}
