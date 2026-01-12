package org.common.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RoomDto {
    private Long id;

    @NotNull
    private Long hotelId;

    // Номер комнаты (любой идентификатор; строка на случай букв/корпусов)
    @NotNull
    private String number;

    // Эксплуатационная доступность: ремонт/вывод из эксплуатации и т.п.
    @NotNull
    private Boolean available;

    // Счётчик бронирований для агрегаций/рекомендаций
    @NotNull
    private Integer timesBooked;
}
