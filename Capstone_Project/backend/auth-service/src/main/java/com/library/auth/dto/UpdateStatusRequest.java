package com.library.auth.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
