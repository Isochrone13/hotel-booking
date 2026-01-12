package org.common.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    // JWT
    private String token;
    // Срок жизни в секундах (для фронта/клиента)
    private long expiresInSeconds;
}

