package org.hotel.service;

import lombok.RequiredArgsConstructor;
import org.common.exception.ConflictException;
import org.common.exception.NotFoundException;
import org.hotel.domain.Room;
import org.hotel.domain.RoomLock;
import org.hotel.repository.RoomLockRepository;
import org.hotel.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final RoomRepository roomRepository;
    private final RoomLockRepository lockRepository;

    @Transactional
    public void confirmAvailability(long roomId, LocalDate start, LocalDate end, String requestId) {
        // Идемпотентность: если уже ставили lock на этот requestId - считаем ОК и не дублируем
        if (lockRepository.findByRequestId(requestId).isPresent()) {
            return;
        }

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new NotFoundException("Room not found: " + roomId));

        // available=false означает комната недоступна из-за эксплуатации/ремонта
        if (Boolean.FALSE.equals(room.getAvailable())) {
            throw new ConflictException("Room is unavailable (maintenance)");
        }

        // Проверяем пересечение дат с уже существующими lock’ами, чтобы не позволить двум бронированиям захватить одну комнату на одни даты
        boolean overlap = lockRepository.existsOverlap(room, start, end);
        if (overlap) {
            throw new ConflictException("Room is already locked for requested dates");
        }

        // Если всё ок — создаём RoomLock (временная блокировка)
        RoomLock lock = RoomLock.builder()
                .room(room)
                .startDate(start)
                .endDate(end)
                .requestId(requestId)
                .createdAt(Instant.now())
                .build();
        lockRepository.save(lock);
    }

    @Transactional
    public void release(String requestId) {
        // Компенсация: удаляем lock по requestId
        // если lock уже нет — delete просто ничего не сделает
        lockRepository.deleteByRequestId(requestId);
    }
}
