package org.hotel.controller;

import lombok.RequiredArgsConstructor;
import org.common.dto.HotelDto;
import org.common.dto.RoomDto;
import org.hotel.domain.Room;
import org.hotel.repository.HotelRepository;
import org.hotel.service.RoomQueryService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class HotelQueryController {

    private final HotelRepository hotelRepo;
    private final RoomQueryService roomQuery;

    @GetMapping("/hotels")
    public List<HotelDto> hotels() {
        return hotelRepo.findAll().stream().map(h -> {
            HotelDto dto = new HotelDto();
            dto.setId(h.getId());
            dto.setName(h.getName());
            dto.setCity(h.getCity());
            dto.setAddress(h.getAddress());
            return dto;
        }).toList();
    }

    @GetMapping("/rooms/recommend")
    public List<RoomDto> recommend(@RequestParam("start") String start,
                                   @RequestParam("end") String end) {
        var s = LocalDate.parse(start);
        var e = LocalDate.parse(end);
        return roomQuery.recommended(s, e).stream().map(this::toDto).toList();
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
