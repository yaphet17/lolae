package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * Allowed browser origins for the read/upload API (NFR-5). Defaults to {@code *} (any origin) for local
 * demo convenience; production pins the UI origin so credentialed cross-origin requests are not accepted
 * from arbitrary sites. A single {@code *} entry keeps the permissive pattern; any explicit list is used
 * verbatim.
 */
@ConfigurationProperties(prefix = "lolae.cors")
public record CorsProperties(@DefaultValue("*") List<String> allowedOrigins) {

    public boolean allowsAnyOrigin() {
        // Any list containing "*" is treated as "any origin" and routed to allowedOriginPatterns —
        // Spring rejects a literal "*" in setAllowedOrigins when credentials are allowed.
        return allowedOrigins.contains("*");
    }
}
