package com.library.borrow.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notification-service", configuration = FeignConfig.class)
public interface NotificationClient {

    @PostMapping("/internal/notifications")
    void sendNotification(@RequestBody ClientDtos.CreateNotificationRequestDto request);
}
