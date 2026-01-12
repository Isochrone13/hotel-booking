package org.booking.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "bookings",
        uniqueConstraints = {
                // Повторный запрос будет находить уже созданную бронь
                @UniqueConstraint(name = "uk_bookings_request_id", columnNames = "request_id")
        }
)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Храним userId числом (без связи @ManyToOne)
    @Column(name = "user_id", nullable = false)
    private Long userId;

    // roomId — ссылка на комнату в другом сервисе (hotel-service)
    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    // PENDING -> CONFIRMED или CANCELLED
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    // X-Request-Id (или сгенерированный) — ключ идемпотентности и трассировки
    @Column(name = "request_id", nullable = false, length = 80)
    private String requestId;

    // Когда создано
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    // Когда последний раз меняли статус/поля
    @Column(name = "last_updated_at", nullable = false)
    private Instant lastUpdatedAt;
}
