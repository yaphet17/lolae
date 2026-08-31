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
