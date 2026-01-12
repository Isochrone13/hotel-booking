package org.booking.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

@Component
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {

        // 1) Основной вариант: claim "roles": ["USER","ADMIN"...], чтобы токен мог содержать несколько ролей
        List<String> roles = jwt.getClaimAsStringList("roles");

        // 2) fallback: claim "role": "USER", чтобы поддержать токены старого/упрощенного формата
        if (roles == null || roles.isEmpty()) {
            String role = jwt.getClaimAsString("role");
            roles = (role == null || role.isBlank()) ? List.of() : List.of(role);
        }

        // Превращаем роли в authorities формата ROLE_*, т.к. Spring Security проверяет именно GrantedAuthority
        Collection<? extends GrantedAuthority> authorities = roles.stream()
                .filter(r -> r != null && !r.isBlank())
                .map(r -> (GrantedAuthority) () -> "ROLE_" + r) // Важно: роли ожидаются как USER/ADMIN, без ROLE_
                .toList();

        // Subject используем как principal name (auth.getName() будет = subject)
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
