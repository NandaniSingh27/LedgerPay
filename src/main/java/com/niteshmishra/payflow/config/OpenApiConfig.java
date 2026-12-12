package com.niteshmishra.payflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI payflowOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayFlow API")
                        .description("A payment orchestration and ledger engine — "
                                + "idempotent payments, double-entry accounting, "
                                + "and signed webhook delivery.")
                        .version("v1.0")
                        .contact(new Contact()
                                .name("Nitesh Mishra")
                                .url("https://github.com/niteshmishra0201")))
                .components(new Components()
                        .addSecuritySchemes("ApiKeyAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .name("X-API-KEY"))
                        .addSecuritySchemes("BearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("ApiKeyAuth"))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"));
    }
}