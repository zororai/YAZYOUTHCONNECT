package com.yaz.youthconnect.config;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestDataArgumentResolver;

import tools.jackson.databind.ObjectMapper;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ObjectMapper objectMapper;
    private final MediaStorage mediaStorage;

    public WebConfig(ObjectMapper objectMapper, MediaStorage mediaStorage) {
        this.objectMapper = objectMapper;
        this.mediaStorage = mediaStorage;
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
    }
}
