package org.booking.integration;

import lombok.RequiredArgsConstructor;
import org.common.dto.RoomDto;
import org.common.exception.ConflictException;
import org.common.exception.RemoteCallException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class HotelClient {

    private final WebClient.Builder lbWebClient;

    private WebClient hotel() {
        return lbWebClient.baseUrl("lb://HOTEL-SERVICE").build();
    }

    // получить рекомендованные комнаты
    public List<RoomDto> recommend(LocalDate start, LocalDate end, String userJwt, String requestId) {
        return hotel().get()
                .uri(uri -> uri.path("/api/rooms/recommend")
                        // важный момент: явно строками (на случай кастомных конвертеров/кодеков)
                        .queryParam("start", start.toString())
                        .queryParam("end", end.toString())
                        .build())
                .header("X-Request-Id", requestId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .onStatus(s -> s.is4xxClientError() || s.is5xxServerError(),
                        r -> r.bodyToMono(String.class)
                                .map(body -> new RemoteCallException("hotel recommend failed: " + body)))
                .bodyToFlux(RoomDto.class)
                .collectList()
                .block();
    }

    // подтверждение доступности комнаты
    public void confirmAvailability(long roomId,
                                    LocalDate start,
                                    LocalDate end,
                                    String requestId,
                                    String bookingId,
                                    String serviceJwt) {

        // 🔥 ключевой фикс: не шлём DTO, а гарантируем точные JSON-ключи и строковые даты
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("startDate", start.toString());
        body.put("endDate", end.toString());
        body.put("requestId", requestId);
        body.put("bookingId", bookingId);

        hotel().post()
                .uri("/api/rooms/{id}/confirm-availability", roomId)
                .header("X-Request-Id", requestId)
                .header("X-Booking-Id", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .onStatus(status -> status.value() == 409,
                        r -> r.bodyToMono(String.class)
                                .map(resp -> new ConflictException("room is not available: " + resp)))
                .onStatus(status -> status.isError(),
                        r -> r.bodyToMono(String.class)
                                .map(resp -> new RemoteCallException("hotel ... failed: " + resp)))
                .toBodilessEntity()
                .block();
    }

    // снятие временной блокировки
    public void release(long roomId, String requestId, String bookingId, String serviceJwt) {

        // аналогично: явный JSON (а не DTO), чтобы точно дошёл requestId
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", requestId);

        hotel().post()
                .uri("/api/rooms/{id}/release", roomId)
                .header("X-Request-Id", requestId)
                .header("X-Booking-Id", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .toBodilessEntity()
                .block();
    }

    public void incrementTimesBooked(long roomId, String bookingId, String requestId, String serviceJwt) {
        hotel().post()
                .uri("/internal/rooms/{id}/increment-times-booked", roomId)
                .header("X-Request-Id", requestId)
                .header("X-Booking-Id", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                .retrieve()
                .toBodilessEntity()
                .block();
    }
}
