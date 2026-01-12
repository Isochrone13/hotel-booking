package org.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ConfirmAvailabilityRequest {
    @NotNull
    private LocalDate startDate;
    @NotNull
    private LocalDate endDate;
    // Идемпотентность: одинаковый requestId = одна и та же операция
    @NotBlank
    private String requestId;
    // необязательный сквозной идентификатор процесса (для логов)
    private String bookingId;
}

