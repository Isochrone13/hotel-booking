package org.common.dto;

import lombok.Data;
import org.common.models.BookingStatus;

import java.time.Instant;
import java.time.LocalDate;

@Data
public class BookingDto {
    private Long id;
    private Long userId;
    private Long roomId;
    private LocalDate startDate;
    private LocalDate endDate;
    private BookingStatus status;
    private Instant createdAt;
}

