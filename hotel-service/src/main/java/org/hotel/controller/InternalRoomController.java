package org.hotel.controller;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.common.exception.BadRequestException;
import org.hotel.service.AvailabilityService;
import org.hotel.service.StatisticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping
public class InternalRoomController {

    private final AvailabilityService availability;
    private final StatisticsService statistics;

    @PostMapping("/api/rooms/{id}/confirm-availability")
    public ResponseEntity<Void> confirm(@PathVariable("id") long roomId,
                                        @Valid @RequestBody ObjectNode body,
                                        @RequestHeader(value = "X-Request-Id", required = false) String headerReqId) {

        String requestId = textOrNull(body, "requestId");
        if (requestId == null) requestId = headerReqId;
        if (requestId == null || requestId.isBlank()) throw new BadRequestException("requestId is required");

        LocalDate start = LocalDate.parse(requireText(body, "startDate"));
        LocalDate end = LocalDate.parse(requireText(body, "endDate"));

        availability.confirmAvailability(roomId, start, end, requestId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/api/rooms/{id}/release")
    public ResponseEntity<Void> release(@PathVariable("id") long roomId,
                                        @RequestBody(required = false) ObjectNode body,
                                        @RequestHeader(value = "X-Request-Id", required = false) String headerReqId) {

        String requestId = (body == null) ? null : textOrNull(body, "requestId");
        if (requestId == null) requestId = headerReqId;
        if (requestId == null || requestId.isBlank()) throw new BadRequestException("requestId is required");

        availability.release(requestId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/internal/rooms/{id}/increment-times-booked")
    public ResponseEntity<Void> increment(@PathVariable("id") long roomId) {
        statistics.incrementTimesBooked(roomId);
        return ResponseEntity.ok().build();
    }

    private static String requireText(ObjectNode body, String field) {
        String v = textOrNull(body, field);
        if (v == null || v.isBlank()) throw new BadRequestException(field + " is required");
        return v.trim();
    }

    private static String textOrNull(ObjectNode body, String field) {
        if (body == null || !body.has(field) || body.get(field).isNull()) return null;
        return body.get(field).asText(null);
    }
}
