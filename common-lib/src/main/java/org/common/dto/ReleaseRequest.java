package org.common.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ReleaseRequest {
    @NotBlank
    private String requestId;
}