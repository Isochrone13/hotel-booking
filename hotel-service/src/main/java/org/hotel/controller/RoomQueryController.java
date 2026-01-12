package org.hotel.controller;

import lombok.RequiredArgsConstructor;
import org.common.dto.RoomDto;
import org.hotel.domain.Room;
import org.hotel.repository.RoomRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/rooms")
public class RoomQueryController {

    private final RoomRepository rooms;

    @GetMapping
    public List<RoomDto> allRooms() {
        return rooms.findAll().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public RoomDto roomById(@PathVariable Long id) {
        Room r = rooms.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Room not found: " + id));
        return toDto(r);
    }

    @GetMapping("/stats")
    public List<RoomDto> stats() {
        return rooms.findAll().stream()
                .sorted((a, b) -> {
                    int c = Long.compare(b.getTimesBooked(), a.getTimesBooked());
                    return (c != 0) ? c : Long.compare(a.getId(), b.getId());
                })
                .map(this::toDto)
                .toList();
    }

    private RoomDto toDto(Room r) {
        RoomDto dto = new RoomDto();
        dto.setId(r.getId());
        dto.setHotelId(r.getHotel().getId());
        dto.setNumber(r.getNumber());
        dto.setAvailable(r.getAvailable());
        dto.setTimesBooked(Math.toIntExact(r.getTimesBooked()));
        return dto;
    }
}
