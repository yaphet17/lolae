package io.lolae.api.common.security;

import io.lolae.api.common.config.AuthProperties;
import io.lolae.api.common.config.CorsProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {

    private final AuthProperties authProperties;
    private final CorsProperties corsProperties;
    private final WebhookAuthFilter webhookAuthFilter;
    private final ObjectProvider<GipAuthenticationFilter> gipAuthenticationFilter;

    public SecurityConfig(AuthProperties authProperties, CorsProperties corsProperties,
                          WebhookAuthFilter webhookAuthFilter,
                          ObjectProvider<GipAuthenticationFilter> gipAuthenticationFilter) {
        this.authProperties = authProperties;
        this.corsProperties = corsProperties;
        this.webhookAuthFilter = webhookAuthFilter;
        this.gipAuthenticationFilter = gipAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    auth.requestMatchers("/actuator/health/**", "/actuator/info").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/v1/transcripts").permitAll();
                    // The OAuth redirect from Google carries no bearer token; the signed state authenticates it.
                    auth.requestMatchers(HttpMethod.GET, "/v1/integrations/meet/callback").permitAll();
                    if (authProperties.enabled()) {
                        auth.anyRequest().authenticated();
                    } else {
                        auth.anyRequest().permitAll();
                    }
                })
                .addFilterBefore(webhookAuthFilter, UsernamePasswordAuthenticationFilter.class);

        gipAuthenticationFilter.ifAvailable(filter ->
                http.addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        if (corsProperties.allowsAnyOrigin()) {
            configuration.setAllowedOriginPatterns(List.of("*"));
        } else {
            configuration.setAllowedOrigins(corsProperties.allowedOrigins());
        }
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
