package com.raghav.monitor.common;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "API Health & Observability Platform",
                version = "0.1.0",
                description = "Monitor microservice health, track performance metrics, and receive threshold-based alerts."
        )
)
public class OpenApiConfig {}
