package org.common.models;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class RoomRecommendRequest {
    @NotNull
    private LocalDate startDate;
    @NotNull
    private LocalDate endDate;

    // Необязательный лимит выдачи (по умолчанию 10)
    private Integer limit = 10;
}
