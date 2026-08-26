package io.lolae.api.common.security;

import jakarta.servlet.http.HttpServletRequest;

/** Resolves the application-relative request path, tolerant of context path and of MockMvc. */
final class RequestPaths {

    private RequestPaths() {
    }

    static String of(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
