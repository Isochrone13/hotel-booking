package org.booking.repository;

import org.booking.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // чтобы находить пользователя по логину при аутентификации
    Optional<User> findByUsername(String username);

    // чтобы быстро проверить конфликт при регистрации/создании пользователя
    boolean existsByUsername(String username);
}
