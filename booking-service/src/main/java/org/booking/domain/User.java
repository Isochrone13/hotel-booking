package org.booking.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                // чтобы username был уникальным (нельзя завести двух одинаковых логинов)
                @UniqueConstraint(name = "uk_users_username", columnNames = "username")
        }
)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String username;

    @Column(nullable = false, length = 120)
    private String password; // BCrypt hash

    @Column(nullable = false, length = 20)
    private String role; // USER / ADMIN
}
