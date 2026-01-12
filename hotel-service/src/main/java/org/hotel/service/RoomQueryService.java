package org.hotel.service;

import lombok.RequiredArgsConstructor;
import org.hotel.domain.Room;
import org.hotel.repository.RoomRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RoomQueryService {
    private final RoomRepository roomRepository;

    public List<Room> freeRooms(LocalDate start, LocalDate end) {
        return roomRepository.findFreeRooms(start, end);
    }

    public List<Room> recommended(LocalDate start, LocalDate end) {
        return roomRepository.findRecommendedRooms(start, end);
    }
}
