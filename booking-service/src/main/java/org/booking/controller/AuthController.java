package org.booking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.booking.service.AuthService;
import org.common.dto.AuthRequest;
import org.common.dto.AuthResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody AuthRequest req) {
        // чтобы создать нового пользователя и сразу вернуть JWT
        return authService.register(req);
    }

    @PostMapping("/auth")
    public AuthResponse auth(@Valid @RequestBody AuthRequest req) {
        // чтобы проверить логин/пароль и вернуть JWT
        return authService.auth(req);
    }
}
