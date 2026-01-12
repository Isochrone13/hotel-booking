package org.hotel.repository;

import org.hotel.domain.Room;
import org.hotel.domain.RoomLock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface RoomLockRepository extends JpaRepository<RoomLock, Long> {

    Optional<RoomLock> findByRequestId(String requestId);

    @Query("""
        select (count(l) > 0) from RoomLock l
        where l.room = :room
          and (l.endDate > :start and l.startDate < :end)
        """)
    boolean existsOverlap(Room room, LocalDate start, LocalDate end);

    void deleteByRequestId(String requestId);
}

