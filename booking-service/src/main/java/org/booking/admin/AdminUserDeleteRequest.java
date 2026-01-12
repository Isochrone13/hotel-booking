package org.booking.admin;

import jakarta.validation.constraints.NotNull;

public class AdminUserDeleteRequest {
    @NotNull
    private Long id;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
}
