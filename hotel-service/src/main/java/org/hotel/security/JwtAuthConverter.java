package org.hotel.security;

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

        List<String> roles = jwt.getClaimAsStringList("roles");

        if (roles == null || roles.isEmpty()) {
            String role = jwt.getClaimAsString("role");
            roles = (role == null || role.isBlank()) ? List.of() : List.of(role);
        }

        Collection<? extends GrantedAuthority> authorities = roles.stream()
                .filter(r -> r != null && !r.isBlank())
                .map(r -> (GrantedAuthority) () -> "ROLE_" + r)
                .toList();

        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
