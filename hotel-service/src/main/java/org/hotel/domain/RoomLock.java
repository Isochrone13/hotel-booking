package org.hotel.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "room_locks",
        indexes = {
                @Index(name="idx_room_lock_room", columnList = "room_id"),
                @Index(name="idx_room_lock_period", columnList = "start_date,end_date")
        },
        uniqueConstraints = @UniqueConstraint(name="uk_room_lock_request", columnNames = "request_id")
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RoomLock {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch=FetchType.LAZY, optional=false)
    @JoinColumn(name="room_id")
    private Room room;

    @Column(name="start_date", nullable=false)
    private LocalDate startDate;

    @Column(name="end_date", nullable=false)
    private LocalDate endDate;

    /** идемпотентность удалённого вызова */
    @Column(name="request_id", nullable=false, updatable=false, unique=true)
    private String requestId;

    @Column(name="created_at", nullable=false, updatable=false)
    private Instant createdAt;
}

