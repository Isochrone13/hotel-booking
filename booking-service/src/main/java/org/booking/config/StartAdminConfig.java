package org.booking.config;

import lombok.RequiredArgsConstructor;
import org.booking.domain.User;
import org.booking.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
public class StartAdminConfig {

    @Bean
    CommandLineRunner seedAdmin(UserRepository users, PasswordEncoder encoder) {
        // CommandLineRunner выполняется один раз при старте Spring Boot приложения, чтобы “подготовить” начальные данные в H2 (admin пользователь)
        return args -> {
            var opt = users.findByUsername("admin");

            if (opt.isEmpty()) {
                // Если admin отсутствует - создаём
                users.save(User.builder()
                        .username("admin")
                        // Храним пароль только в виде BCrypt-хеша
                        .password(encoder.encode("admin"))
                        .role("ADMIN")
                        .build());
                return;
            }

            // Если admin уже есть - приводим к эталону (role=ADMIN, пароль=admin)
            // Делаем это, чтобы после перезапуска H2/миграций admin не сломался
            User u = opt.get();
            boolean changed = false;

            if (u.getRole() == null || !u.getRole().equalsIgnoreCase("ADMIN")) {
                u.setRole("ADMIN");
                changed = true;
            }

            // Если пароль в БД не совпадает (или не BCrypt) - перезапишем корректным BCrypt("admin")
            try {
                if (!encoder.matches("admin", u.getPassword())) {
                    u.setPassword(encoder.encode("admin"));
                    changed = true;
                }
            } catch (Exception e) {
                // На случай если в БД лежит мусор/неподдерживаемый формат
                u.setPassword(encoder.encode("admin"));
                changed = true;
            }

            if (changed) {
                // Сохраняем обновления только если реально что-то меняли
                users.save(u);
            }
        };
    }
}
