package org.hotel.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "rooms")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ВАЖНО: твой код ожидает room.getHotel() и builder.hotel(hotel)
    // EAGER — чтобы не ловить LazyInitializationException при маппинге в DTO в контроллере
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "hotel_id", nullable = false)
    @JsonIgnoreProperties({"rooms"}) // чтобы случайно не словить рекурсию при JSON
    private Hotel hotel;

    @Transient
    public Long getHotelId() {
        return hotel == null ? null : hotel.getId();
    }

    @Column(nullable = false, length = 20)
    private String number;

    // твой код ожидает getAvailable()
    @Builder.Default
    @Column(nullable = false)
    private Boolean available = true;

    // ВАЖНО: твой код/DTO ожидает Integer (ошибка long -> Integer)
    @Builder.Default
    @Column(name = "times_booked", nullable = false)
    private Integer timesBooked = 0;

    @PrePersist
    void prePersist() {
        if (available == null) available = true;
        if (timesBooked == null) timesBooked = 0;
    }
}
