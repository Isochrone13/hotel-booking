package org.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity // Включаем security именно для WebFlux
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        return http
                // Отключаем CSRF, потому что gateway обычно работает как stateless API-proxy
                .csrf(ServerHttpSecurity.CsrfSpec::disable)

                .authorizeExchange(ex -> ex
                        // Actuator эндпоинты оставляем открытыми (health/gateway и т.п.)
                        .pathMatchers("/actuator/**").permitAll()

                        // Всё остальное тоже разрешаем, чтобы gateway не мешал сервисам проверять JWT самим
                        .anyExchange().permitAll()
                )

                // Отключаем ненужные механизмы аутентификации (для API не нужно)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)

                .build();
    }
}
