package com.library.notification;

import com.library.notification.dto.CreateNotificationRequest;
import com.library.notification.dto.NotificationResponse;
import com.library.notification.exception.ApiException;
import com.library.notification.repository.NotificationRepository;
import com.library.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class NotificationServiceTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    @Test
    void createIsIdempotentByEventKeyAndOwnershipEnforcedOnMarkRead() {
        CreateNotificationRequest req = new CreateNotificationRequest(
                3L, "OVERDUE", "Your loan is overdue", "loan-overdue-1");

        NotificationResponse first = notificationService.createIdempotent(req);
        NotificationResponse second = notificationService.createIdempotent(req);

        assertThat(first.id()).isEqualTo(second.id());
        assertThat(notificationRepository.count()).isEqualTo(1);

        assertThatThrownBy(() -> notificationService.markAsRead(first.id(), 4L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        NotificationResponse read = notificationService.markAsRead(first.id(), 3L);
        assertThat(read.read()).isTrue();
    }
}
