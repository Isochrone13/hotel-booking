package org.booking.service;

import lombok.RequiredArgsConstructor;
import org.booking.domain.User;
import org.booking.admin.*;
import org.booking.repository.UserRepository;
import org.common.exception.ConflictException;
import org.common.exception.NotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    private static final Set<String> ALLOWED_ROLES = Set.of("USER", "ADMIN", "SERVICE");

    @Transactional
    public AdminUserDto create(AdminUserCreateRequest req) {
        // чтобы не создать двух пользователей с одинаковым username
        if (users.existsByUsername(req.getUsername())) {
            throw new ConflictException("Username already exists");
        }

        // чтобы роль была предсказуемой (если не указали - USER)
        String role = normalizeRole(req.getRole(), "USER");

        User u = User.builder()
                .username(req.getUsername())
                // чтобы никогда не хранить пароль в сыром виде
                .password(encoder.encode(req.getPassword()))
                .role(role)
                .build();

        u = users.save(u);
        return toDto(u);
    }

    @Transactional
    public AdminUserDto patch(AdminUserUpdateRequest req) {
        User u = users.findById(req.getId())
                .orElseThrow(() -> new NotFoundException("User not found: " + req.getId()));

        // Если пришёл username, обновляем, но защищаемся от конфликта уникальности
        if (req.getUsername() != null && !req.getUsername().isBlank()) {
            String newUsername = req.getUsername().trim();
            if (!newUsername.equals(u.getUsername()) && users.existsByUsername(newUsername)) {
                throw new ConflictException("Username already exists");
            }
            u.setUsername(newUsername);
        }

        // Если пришёл password, сохраняем как BCrypt
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            u.setPassword(encoder.encode(req.getPassword()));
        }

        // Если пришла роль, нормализуем и фильтруем по белому списку
        if (req.getRole() != null && !req.getRole().isBlank()) {
            u.setRole(normalizeRole(req.getRole(), u.getRole()));
        }

        u = users.save(u);
        return toDto(u);
    }

    @Transactional
    public void delete(AdminUserDeleteRequest req) {
        User u = users.findById(req.getId())
                .orElseThrow(() -> new NotFoundException("User not found: " + req.getId()));
        // чтобы удалить пользователя целиком
        users.delete(u);
    }

    private String normalizeRole(String roleRaw, String defaultRole) {
        // чтобы роль не зависела от регистра/пробелов и имела дефолт
        String role = (roleRaw == null || roleRaw.isBlank())
                ? defaultRole
                : roleRaw.trim().toUpperCase();

        if (!ALLOWED_ROLES.contains(role)) {
            // чтобы админ случайно не создал мусорную роль и не сломал security
            role = defaultRole;
        }
        return role;
    }

    private AdminUserDto toDto(User u) {
        // Делаем DTO без пароля, чтобы не утекали чувствительные данные
        return new AdminUserDto(u.getId(), u.getUsername(), u.getRole());
    }
}
