package org.common.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class BookingCreateRequest {

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate endDate;

    // если true — roomId игнорируется
    private Boolean autoSelect = false;

    // нужен только если autoSelect=false
    private Long roomId;
}
