package org.booking.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.booking.service.BookingFlowService;
import org.common.dto.BookingCreateRequest;
import org.common.dto.BookingDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class BookingController {

    private final BookingFlowService flow;

    @PostMapping("/booking")
    public ResponseEntity<BookingDto> create(@Valid @RequestBody BookingCreateRequest req,
                                             @RequestHeader(value = "X-Request-Id", required = false) String requestId,
                                             @Parameter(hidden = true) JwtAuthenticationToken auth) {

        // чтобы создать бронирование:
        // 1) локально создаём Booking(PENDING)
        // 2) зовём hotel-service confirm-availability
        // 3) CONFIRMED или CANCELLED + компенсация release
        BookingDto dto = flow.createBooking(req, requestId, auth);

        // Возвращаем bookingId в заголовке — удобно для клиента и сквозных логов
        return ResponseEntity.ok()
                .header("X-Booking-Id", String.valueOf(dto.getId()))
                .body(dto);
    }

    @GetMapping("/bookings")
    public List<BookingDto> myBookings(@Parameter(hidden = true) JwtAuthenticationToken auth) {
        // чтобы пользователь получил список своих бронирований, auth нужен, чтобы понять userId (из JWT)
        return flow.myBookings(auth);
    }

    @GetMapping("/booking/{id}")
    public BookingDto getById(@PathVariable Long id,
                              @Parameter(hidden = true) JwtAuthenticationToken auth) {
        // чтобы пользователь мог посмотреть конкретную бронь (либо бронь принадлежит пользователю, либо роль ADMIN)
        return flow.getBooking(id, auth);
    }

    @DeleteMapping("/booking/{id}")
    public BookingDto cancel(@PathVariable Long id,
                             @RequestHeader(value = "X-Request-Id", required = false) String requestId,
                             @Parameter(hidden = true) JwtAuthenticationToken auth) {

        // чтобы отменить бронь (меняем статус на CANCELLED и (если нужно) делаем компенсационные вызовы)
        return flow.cancelBooking(id, requestId, auth);
    }
}
