package org.common.models;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import lombok.Data;

import java.time.LocalDate;

@Data
public class BookingCreateRequest {

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate endDate;

    // Задаётся, если autoSelect=false
    private Long roomId;

    // Если true — roomId игнорируется, система подберёт номер автоматически
    private Boolean autoSelect = Boolean.FALSE;

    @AssertTrue(message = "endDate must be after startDate")
    public boolean isDatesValid() {
        return startDate != null && endDate != null && endDate.isAfter(startDate);
    }

    @AssertTrue(message = "either provide roomId or set autoSelect=true")
    public boolean isSelectionValid() {
        return Boolean.TRUE.equals(autoSelect) || roomId != null;
    }
}
