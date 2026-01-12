package org.hotel.repository;

import org.hotel.domain.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface RoomRepository extends JpaRepository<Room, Long> {

    @Query("""
        select r from Room r
        where r.available = true
          and not exists (
            select 1 from RoomLock l
            where l.room = r
              and (l.endDate > :start and l.startDate < :end)
          )
        """)
    List<Room> findFreeRooms(LocalDate start, LocalDate end);

    @Query("""
        select r from Room r
        where r.available = true
          and not exists (
            select 1 from RoomLock l
            where l.room = r
              and (l.endDate > :start and l.startDate < :end)
          )
        order by r.timesBooked asc, r.id asc
        """)
    List<Room> findRecommendedRooms(LocalDate start, LocalDate end);
}
