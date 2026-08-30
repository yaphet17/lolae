package io.lolae.api.common.security;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Verifies the Google Identity Platform ID token on user-facing requests (D8, POC pattern). A valid
 * token from a verified account sets the security context to the Firebase user; the webhook path is left
 * to its own filter. An unverified email+password account is treated as unauthenticated (→ 401), so the
 * verification gate holds even if the client bypasses the browser flow ({@link VerifiedEmailPolicy}).
 */
@Component
@ConditionalOnProperty(prefix = "lolae.auth", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GipAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final FirebaseAuth firebaseAuth;

    public GipAuthenticationFilter(FirebaseAuth firebaseAuth) {
        this.firebaseAuth = firebaseAuth;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "/v1/transcripts".equals(RequestPaths.of(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            FirebaseToken token = firebaseAuth.verifyIdToken(header.substring(BEARER.length()));
            if (VerifiedEmailPolicy.accepts(token.isEmailVerified(), signInProvider(token))) {
                var authentication = new UsernamePasswordAuthenticationToken(
                        token, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                SecurityContextHolder.clearContext();
            }
        } catch (Throwable t) {
            SecurityContextHolder.clearContext();
        }
        filterChain.doFilter(request, response);
    }

    /** The Identity Platform sign-in method from the token's {@code firebase.sign_in_provider} claim. */
    private static String signInProvider(FirebaseToken token) {
        if (token.getClaims().get("firebase") instanceof Map<?, ?> firebase) {
            Object provider = firebase.get("sign_in_provider");
            if (provider != null) {
                return provider.toString();
            }
        }
        return null;
    }
}
