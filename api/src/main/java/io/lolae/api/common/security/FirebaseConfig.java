package io.lolae.api.common.security;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Initializes the Firebase Admin SDK for Identity Platform token verification (D8). Uses Application
 * Default Credentials (Cloud Run service account in production; {@code gcloud auth application-default
 * login} locally). Created only when user auth is enabled.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "lolae.auth", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FirebaseConfig {

    @Bean
    public FirebaseApp firebaseApp(@Value("${spring.cloud.gcp.project-id:}") String projectId) {
        if (!FirebaseApp.getApps().isEmpty()) {
            return FirebaseApp.getInstance();
        }
        try {
            FirebaseOptions.Builder options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.getApplicationDefault());
            if (projectId != null && !projectId.isBlank()) {
                options.setProjectId(projectId);
            }
            return FirebaseApp.initializeApp(options.build());
        } catch (IOException e) {
            throw new LolaeException("Failed to initialize Firebase (no application default credentials?): "
                    + e.getMessage());
        }
    }

    @Bean
    public FirebaseAuth firebaseAuth(FirebaseApp firebaseApp) {
        return FirebaseAuth.getInstance(firebaseApp);
    }
}
