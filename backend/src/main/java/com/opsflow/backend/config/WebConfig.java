package com.opsflow.backend.config;

import com.opsflow.backend.security.CurrentUserArgumentResolver;
import com.opsflow.backend.security.IntegrationTokenVerifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final IntegrationTokenVerifier integrationTokenVerifier;

    public WebConfig(IntegrationTokenVerifier integrationTokenVerifier) {
        this.integrationTokenVerifier = integrationTokenVerifier;
    }

    // Makineden makineye uç noktalar JWT yerine entegrasyon token'ı ister
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(integrationTokenVerifier).addPathPatterns("/api/integrations/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }
}
