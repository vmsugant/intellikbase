package com.kbase.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    /** OpenAPI components key; use in {@code @SecurityRequirement} on secured controllers if overriding defaults. */
    public static final String BEARER_JWT = "bearer-jwt";

    @Bean
    OpenAPI kbaseOpenAPI() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("KBase API")
                                .description("Articles, folders, tags, and JWT authentication.")
                                .version("0.0.1-SNAPSHOT"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_JWT))
                .components(
                        new Components()
                                .addSecuritySchemes(
                                        BEARER_JWT,
                                        new SecurityScheme()
                                                .type(SecurityScheme.Type.HTTP)
                                                .scheme("bearer")
                                                .bearerFormat("JWT")
                                                .description(
                                                        "Obtain a token via POST /api/auth/register or POST /api/auth/login, then Authorize here.")));
    }
}
