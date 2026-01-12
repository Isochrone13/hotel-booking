package org.booking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.booking.admin.*;
import org.booking.service.AdminUserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUsers;

    @PostMapping("/user")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserDto create(@Valid @RequestBody AdminUserCreateRequest req) {
        // чтобы админ мог создавать пользователей (например USER/ADMIN), @Valid гарантирует проверку полей запроса до входа в сервис
        return adminUsers.create(req);
    }

    @PatchMapping("/user")
    public AdminUserDto patch(@Valid @RequestBody AdminUserUpdateRequest req) {
        // чтобы админ мог менять роль/пароль/username (что именно — решает AdminUserService)
        return adminUsers.patch(req);
    }

    @DeleteMapping("/user")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Valid @RequestBody AdminUserDeleteRequest req) {
        // чтобы админ мог удалять пользователя
        adminUsers.delete(req);
    }
}
