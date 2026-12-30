package com.library.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateNotificationRequest(
        @NotNull Long memberId,
        @NotBlank String type,
        @NotBlank String message,
        @NotBlank String eventKey
) {
}
