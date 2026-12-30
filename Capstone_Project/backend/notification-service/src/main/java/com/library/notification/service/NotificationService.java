package com.library.notification.service;

import com.library.notification.dto.CreateNotificationRequest;
import com.library.notification.dto.NotificationResponse;
import com.library.notification.dto.PagedResponse;
import com.library.notification.entity.Notification;
import com.library.notification.exception.ApiException;
import com.library.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public NotificationResponse createIdempotent(CreateNotificationRequest request) {
        Optional<Notification> existing = notificationRepository.findByEventKey(request.eventKey());
        if (existing.isPresent()) {
            return NotificationResponse.from(existing.get());
        }

        Notification notification = new Notification();
        notification.setMemberId(request.memberId());
        notification.setType(request.type());
        notification.setMessage(request.message());
        notification.setEventKey(request.eventKey());
        notification.setRead(false);

        Notification saved = notificationRepository.save(notification);
        log.info("NOTIFICATION [{}] to member {}: {}", saved.getType(), saved.getMemberId(), saved.getMessage());
        return NotificationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<NotificationResponse> getMyNotifications(Long memberId, Pageable pageable) {
        Page<NotificationResponse> page = notificationRepository.findByMemberId(memberId, pageable)
                .map(NotificationResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public NotificationResponse markAsRead(Long id, Long callerMemberId) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND",
                        "Notification not found with id " + id));
        if (!notification.getMemberId().equals(callerMemberId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "You can only mark your own notifications as read");
        }
        notification.setRead(true);
        return NotificationResponse.from(notificationRepository.save(notification));
    }
}
