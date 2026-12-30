package com.library.notification.dto;

import com.library.notification.entity.Notification;
import java.time.Instant;

public record NotificationResponse(
        Long id,
        Long memberId,
        String type,
        String message,
        String eventKey,
        Instant createdAt,
        boolean read
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getMemberId(),
                n.getType(),
                n.getMessage(),
                n.getEventKey(),
                n.getCreatedAt(),
                n.isRead()
        );
    }
}
