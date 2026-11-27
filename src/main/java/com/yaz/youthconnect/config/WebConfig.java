package com.yaz.youthconnect.config;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestDataArgumentResolver;
import com.yaz.youthconnect.security.AdminAccessInterceptor;

import tools.jackson.databind.ObjectMapper;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ObjectMapper objectMapper;
    private final MediaStorage mediaStorage;
    private final AdminAccessInterceptor adminAccess;

    public WebConfig(ObjectMapper objectMapper, MediaStorage mediaStorage, AdminAccessInterceptor adminAccess) {
        this.objectMapper = objectMapper;
        this.mediaStorage = mediaStorage;
        this.adminAccess = adminAccess;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminAccess).addPathPatterns("/api/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new RequestDataArgumentResolver(objectMapper));
    }

    /** Serve uploaded files at /media/** like Django's MEDIA_URL. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = mediaStorage.getRoot().toUri().toString();
        registry.addResourceHandler("/media/**").addResourceLocations(location.endsWith("/") ? location : location + "/");
        // Django STATIC_URL (e.g. /static/certificates/certificate.png)
        registry.addResourceHandler("/static/**").addResourceLocations("classpath:/static/");
    }
}
