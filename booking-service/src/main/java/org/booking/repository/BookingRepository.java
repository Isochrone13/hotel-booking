package org.booking.repository;

import org.booking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    // чтобы повторный POST /booking с тем же X-Request-Id вернул уже созданную бронь
    Optional<Booking> findByRequestId(String requestId);

    // чтобы получить историю бронирований пользователя (сначала самые свежие)
    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);
}
