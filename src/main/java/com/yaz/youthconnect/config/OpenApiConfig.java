package com.yaz.youthconnect.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.yaz.youthconnect.common.RequestData;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Swagger UI: http://localhost:8000/swagger-ui.html
 * OpenAPI JSON: http://localhost:8000/v3/api-docs
 *
 * Click "Authorize" and paste the "access" token from /api/v1/auth/login/.
 */
@Configuration
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";

    static {
        // RequestData is filled from the raw body; each endpoint documents its body explicitly.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(RequestData.class);
    }

    @Bean
    public OpenAPI youthConnectOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Youth Connect API")
                        .version("v1")
                        .description("Java / Spring Boot port of the Youth Connect Django backend. "
                                + "All endpoints keep the original paths under /api/v1/. "
                                + "Responses use the envelope {success, message, status_code, data}."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Paste the 'access' token returned by /api/v1/auth/login/")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    public GroupedOpenApi allApis() {
        return GroupedOpenApi.builder().group("1-all").pathsToMatch("/api/v1/**").build();
    }

    @Bean
    public GroupedOpenApi authApis() {
        return GroupedOpenApi.builder().group("2-auth").pathsToMatch("/api/v1/auth/**").build();
    }

    @Bean
    public GroupedOpenApi mobileApis() {
        return GroupedOpenApi.builder().group("3-mobile-app")
                .pathsToMatch("/api/v1/**")
                .pathsToExclude("/api/v1/auth/**", "/api/v1/admin/**")
                .build();
    }

    @Bean
    public GroupedOpenApi adminApis() {
        return GroupedOpenApi.builder().group("4-admin-panel").pathsToMatch("/api/v1/admin/**").build();
    }
}
