package io.lolae.api.identity;

import com.google.firebase.auth.FirebaseToken;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Resolves a {@link CurrentPrincipal} handler argument from the security context, provisioning the
 * caller's identity on the way ({@link IdentityService}). The Identity Platform token
 * ({@link GipAuthenticationFilter}) supplies the uid, email and name. When user auth is disabled (local
 * demo / tests) there is no token, so the request resolves to a stable local-dev identity — which gets
 * its own user + account like any other, keeping the single-tenant demo path working.
 */
@Component
public class CurrentPrincipalArgumentResolver implements HandlerMethodArgumentResolver {

    static final String DEV_AUTH_PROVIDER_ID = "local-dev";
    private static final String DEV_EMAIL = "local-dev@lolae.local";

    private final IdentityService identity;

    public CurrentPrincipalArgumentResolver(IdentityService identity) {
        this.identity = identity;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(CurrentPrincipal.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof FirebaseToken token) {
            return identity.resolve(token.getUid(), token.getEmail(), token.getName());
        }
        if (authentication != null && authentication.isAuthenticated() && isNamed(authentication)) {
            // Non-Firebase authentication (e.g. tests injecting a principal): the name is the uid.
            return identity.resolve(authentication.getName(), null, null);
        }
        return identity.resolve(DEV_AUTH_PROVIDER_ID, DEV_EMAIL, null);
    }

    private static boolean isNamed(Authentication authentication) {
        String name = authentication.getName();
        return name != null && !name.isBlank() && !"anonymousUser".equals(name);
    }
}
