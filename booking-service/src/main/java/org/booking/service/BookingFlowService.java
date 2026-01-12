package org.booking.service;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.RequiredArgsConstructor;
import org.booking.integration.HotelClient;
import org.booking.domain.Booking;
import org.booking.domain.BookingStatus;
import org.booking.domain.User;
import org.booking.repository.BookingRepository;
import org.booking.repository.UserRepository;
import org.booking.security.JwtService;
import org.common.dto.BookingCreateRequest;
import org.common.dto.BookingDto;
import org.common.dto.RoomDto;
import org.common.exception.NotFoundException;
import org.common.exception.RemoteCallException;
import org.slf4j.MDC;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

@Service
@RequiredArgsConstructor
public class BookingFlowService {

    private final BookingRepository bookings;
    private final UserRepository users;
    private final HotelClient hotelClient;
    private final JwtService jwtService;
    private final RetryRegistry retryRegistry;

    public BookingDto createBooking(BookingCreateRequest req, String requestIdHeader, JwtAuthenticationToken auth) {
        // Берём X-Request-Id или генерируем новый, чтобы поддержать идемпотентность и трассировку
        String requestId = (requestIdHeader == null || requestIdHeader.isBlank())
                ? UUID.randomUUID().toString()
                : requestIdHeader;

        // если бронь с таким requestId уже создана — возвращаем её, чтобы повторный запрос клиента не создал дубль.
        Booking existing = bookings.findByRequestId(requestId).orElse(null);
        if (existing != null) {
            return toDto(existing);
        }

        // auth.getName() = subject из JWT (см. JwtAuthConverter)
        String username = auth.getName();

        // JWT пользователя нужен для USER-вызова recommend (если autoSelect=true)
        String userJwt = auth.getToken().getTokenValue();

        User user = users.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));

        // Определяем комнату: либо по roomId, либо через рекомендации hotel-service
        long roomId = resolveRoomId(req, userJwt, requestId);

        // Шаг 1: локально создаём PENDING
        // Делаем это, чтобы зафиксировать намерение бронирования даже до удалённого confirm
        Booking booking = createPending(user.getId(), roomId, req.getStartDate(), req.getEndDate(), requestId);

        // Дальше удобно логировать с bookingId (в MDC)
        try (var c = MDC.putCloseable("bookingId", booking.getId().toString())) {

            // Генерируем SERVICE-токен для внутренних вызовов hotel-service
            String serviceJwt = jwtService.issueServiceToken();

            // confirm availability оборачиваем в Retry (конфиг берётся из retryRegistry), чтобы переживать временные проблемы сети/таймауты.
            Retry retry = retryRegistry.retry("hotelConfirmRetry");

            Callable<Void> call = Retry.decorateCallable(retry, () -> {
                hotelClient.confirmAvailability(
                        booking.getRoomId(),
                        booking.getStartDate(),
                        booking.getEndDate(),
                        requestId,
                        booking.getId().toString(),
                        serviceJwt
                );
                return null;
            });

            try {
                // Пытаемся подтвердить доступность в hotel-service (может ретраиться)
                call.call();

                // Шаг 2: если confirm прошёл — ставим CONFIRMED локально
                Booking confirmed = updateStatus(booking.getId(), BookingStatus.CONFIRMED);

                // best-effort: инкремент статистики в hotel-service
                // Делаем это, чтобы рекомендации могли сортировать по timesBooked.
                // Если упадёт - бронь всё равно остаётся CONFIRMED.
                try {
                    hotelClient.incrementTimesBooked(
                            confirmed.getRoomId(),
                            confirmed.getId().toString(),
                            requestId,
                            serviceJwt
                    );
                } catch (Exception e) {
                    // не валим весь запрос из-за статистики
                }

                return toDto(confirmed);

            } catch (Exception e) {
                // Если confirm не удался (409/ошибка/таймаут), отменяем локальную бронь
                Booking cancelled = updateStatus(booking.getId(), BookingStatus.CANCELLED);

                // Компенсация: просим hotel-service снять лок (если он был поставлен)
                // Делаем это best-effort: даже если release упадёт, CANCELLED у нас уже зафиксирован.
                try {
                    hotelClient.release(cancelled.getRoomId(), requestId, cancelled.getId().toString(), serviceJwt);
                } catch (Exception ignore) {}

                // Если это RuntimeException (например ConflictException 409) - пробрасываем как есть,
                // чтобы ApiExceptionHandler вернул правильный статус клиенту.
                if (e instanceof RuntimeException re) throw re;

                // Иначе заворачиваем в ошибка удалённого вызова
                throw new RemoteCallException("Booking confirmation failed: " + e.getMessage());
            }
        }
    }

    private long resolveRoomId(BookingCreateRequest req, String userJwt, String requestId) {
        if (Boolean.TRUE.equals(req.getAutoSelect())) {
            // Если autoSelect=true, идём в hotel-service за рекомендациями
            List<RoomDto> rooms = hotelClient.recommend(req.getStartDate(), req.getEndDate(), userJwt, requestId);
            if (rooms == null || rooms.isEmpty()) {
                throw new NotFoundException("No rooms available for given dates");
            }
            // Берём первую (в hotel-service они уже отсортированы по “наилучшей” логике)
            return rooms.get(0).getId();
        }

        // Если autoSelect=false — roomId обязателен
        if (req.getRoomId() == null) {
            throw new NotFoundException("roomId is required when autoSelect=false");
        }
        return req.getRoomId();
    }

    @Transactional
    protected Booking createPending(Long userId, Long roomId, java.time.LocalDate start, java.time.LocalDate end, String requestId) {
        Instant now = Instant.now();
        Booking b = Booking.builder()
                .userId(userId)
                .roomId(roomId)
                .startDate(start)
                .endDate(end)
                .status(BookingStatus.PENDING)
                .requestId(requestId)
                .createdAt(now)
                .lastUpdatedAt(now)
                .build();
        return bookings.save(b);
    }

    @Transactional
    protected Booking updateStatus(Long bookingId, BookingStatus status) {
        Booking b = bookings.findById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking not found: " + bookingId));
        b.setStatus(status);
        b.setLastUpdatedAt(Instant.now());
        return bookings.save(b);
    }

    public BookingDto toDto(Booking b) {
        // Маппим доменную сущность booking-service в общий DTO из common-lib
        BookingDto dto = new BookingDto();
        dto.setId(b.getId());
        dto.setUserId(b.getUserId());
        dto.setRoomId(b.getRoomId());
        dto.setStartDate(b.getStartDate());
        dto.setEndDate(b.getEndDate());

        // чтобы enum в common-lib соответствовал локальному enum по имени
        dto.setStatus(org.common.models.BookingStatus.valueOf(b.getStatus().name()));

        dto.setCreatedAt(b.getCreatedAt());
        return dto;
    }

    @Transactional(readOnly = true)
    public List<BookingDto> myBookings(JwtAuthenticationToken auth) {
        // чтобы показать брони только текущего пользователя
        User user = requireUser(auth);
        return bookings.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public BookingDto getBooking(Long id, JwtAuthenticationToken auth) {
        Booking b = bookings.findById(id)
                .orElseThrow(() -> new NotFoundException("Booking not found: " + id));

        User me = requireUser(auth);

        // чтобы пользователь видел только свои брони, а админ мог видеть любые
        if (!isAdmin(auth) && !b.getUserId().equals(me.getId())) {
            throw new AccessDeniedException("Access denied");
        }
        return toDto(b);
    }

    public BookingDto cancelBooking(Long bookingId, String requestIdHeader, JwtAuthenticationToken auth) {
        // Берём X-Request-Id или генерируем новый (для трассировки/идемпотентности отмены)
        String requestId = (requestIdHeader == null || requestIdHeader.isBlank())
                ? UUID.randomUUID().toString()
                : requestIdHeader.trim(); // Тут ты уже trim() — хорошо, просто выше в createBooking trim нет

        Booking b = bookings.findById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking not found: " + bookingId));

        User me = requireUser(auth);

        // чтобы отменять могли владелец брони или админ
        if (!isAdmin(auth) && !b.getUserId().equals(me.getId())) {
            throw new AccessDeniedException("Access denied");
        }

        // если уже CANCELLED - просто возвращаем текущее
        if (b.getStatus() == BookingStatus.CANCELLED) {
            return toDto(b);
        }

        // Локально переводим в CANCELLED
        Booking cancelled = updateStatus(b.getId(), BookingStatus.CANCELLED);

        // best-effort компенсация: попросить hotel-service release
        // Делаем это, чтобы снять возможный lock (если он ещё висит).
        try {
            String serviceJwt = jwtService.issueServiceToken();
            hotelClient.release(cancelled.getRoomId(), requestId, cancelled.getId().toString(), serviceJwt);
        } catch (Exception ignore) {}

        return toDto(cancelled);
    }

    private User requireUser(JwtAuthenticationToken auth) {
        // Достаём username из subject и ищем локального пользователя
        String username = auth.getName();
        return users.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));
    }

    private boolean isAdmin(JwtAuthenticationToken auth) {
        // Проверяем authority ROLE_ADMIN (формируется JwtAuthConverter’ом)
        return auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
