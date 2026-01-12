package org.hotel.service;

import lombok.RequiredArgsConstructor;
import org.common.exception.NotFoundException;
import org.hotel.domain.Room;
import org.hotel.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StatisticsService {
    private final RoomRepository roomRepository;

    @Transactional
    public void incrementTimesBooked(long roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new NotFoundException("Room not found: " + roomId));
        room.setTimesBooked(room.getTimesBooked() + 1);
        roomRepository.save(room);
    }
}

