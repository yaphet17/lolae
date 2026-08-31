package io.lolae.api.identity.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration(proxyBeanMethods = false)
public class IdentityWebConfig implements WebMvcConfigurer {

    private final CurrentPrincipalArgumentResolver currentPrincipalArgumentResolver;

    public IdentityWebConfig(CurrentPrincipalArgumentResolver currentPrincipalArgumentResolver) {
        this.currentPrincipalArgumentResolver = currentPrincipalArgumentResolver;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentPrincipalArgumentResolver);
    }
}
