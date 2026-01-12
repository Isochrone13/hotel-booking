package org.common.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
public class ApiError {
    private Instant timestamp;
    private String path;
    private String requestId;
    private int status;
    private String error;
    private String message;
    private Map<String, Object> details;
}
