package org.booking.service;

import lombok.RequiredArgsConstructor;
import org.booking.domain.User;
import org.booking.repository.UserRepository;
import org.booking.security.JwtService;
import org.common.exception.ConflictException;
import org.common.exception.UnauthorizedException;
import org.common.dto.AuthRequest;
import org.common.dto.AuthResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(AuthRequest req) {
        // чтобы не регистрировать один и тот же username дважды
        if (users.existsByUsername(req.getUsername())) {
            throw new ConflictException("Username already exists");
        }

        // Создаём пользователя с ролью USER по умолчанию
        User u = User.builder()
                .username(req.getUsername())
                .password(encoder.encode(req.getPassword())) // Храним пароль только как BCrypt
                .role("USER")
                .build();
        users.save(u);

        // Выдаём JWT с ролями, чтобы дальше сервисы могли проверять доступ
        String token = jwtService.issueToken(u.getUsername(), List.of(u.getRole()));
        return new AuthResponse(token);
    }

    public AuthResponse auth(AuthRequest req) {
        // Находим пользователя по username; иначе - 401
        User u = users.findByUsername(req.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Bad credentials"));

        // Сравниваем пароль через BCrypt matcher; иначе - 401
        if (!encoder.matches(req.getPassword(), u.getPassword())) {
            throw new UnauthorizedException("Bad credentials");
        }

        // Выдаём JWT, который клиент будет носить в Authorization: Bearer ...
        String token = jwtService.issueToken(u.getUsername(), List.of(u.getRole()));
        return new AuthResponse(token);
    }
}
