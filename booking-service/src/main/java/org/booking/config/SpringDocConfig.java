package org.booking.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SpringDocConfig {

    @Bean
    public GroupedOpenApi bookingApi() {
        // чтобы swagger подтягивал контроллеры из org.booking.controller
        return GroupedOpenApi.builder()
                .group("booking")
                .packagesToScan("org.booking.controller")
                .pathsToMatch("/**")
                .build();
    }
}
