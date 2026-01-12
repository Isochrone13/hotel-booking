package org.booking.config;

import lombok.RequiredArgsConstructor;
import org.booking.security.JwtAuthConverter;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthConverter jwtAuthConverter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Отключаем CSRF, потому что API stateless и работает по JWT
                .csrf(csrf -> csrf.disable())

                // Отключаем frameOptions, чтобы H2-console работала в iframe
                .headers(h -> h.frameOptions(f -> f.disable()))

                // чтобы не было сессий - каждый запрос самодостаточен с JWT
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth
                        // Actuator (health/info и т.п.) открываем
                        .requestMatchers(EndpointRequest.toAnyEndpoint()).permitAll()

                        // /error открываем, чтобы Spring мог корректно отдавать ошибки без “403 поверх ошибки”
                        .requestMatchers("/error").permitAll()

                        // Публичные эндпойнты (регистрация/логин + swagger/h2)
                        .requestMatchers(
                                "/user/register", "/user/auth",
                                "/v3/api-docs/**",
                                "/swagger-ui/**", "/swagger-ui.html",
                                "/h2-console/**"
                        ).permitAll()

                        // ADMIN ручки пользователей
                        .requestMatchers(HttpMethod.POST, "/user").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/user").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/user").hasRole("ADMIN")

                        // Бронирования доступны USER и ADMIN
                        .requestMatchers("/booking/**", "/bookings/**").hasAnyRole("USER", "ADMIN")

                        // Всё остальное требует JWT
                        .anyRequest().authenticated()
                )

                // Включаем OAuth2 Resource Server + JWT валидацию токена на каждом запросе
                .oauth2ResourceServer(oauth2 -> oauth2
                        // jwtAuthConverter обычно превращает claim "role"/"roles" в GrantedAuthorities ROLE_...
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthConverter))
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt — стандарт для безопасного хранения паролей
        return new BCryptPasswordEncoder();
    }
}
