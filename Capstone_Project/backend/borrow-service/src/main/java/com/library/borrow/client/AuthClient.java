package com.library.borrow.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "auth-service", configuration = FeignConfig.class)
public interface AuthClient {

    @GetMapping("/internal/users/{id}/status")
    ClientDtos.UserStatusDto getUserStatus(@PathVariable("id") Long id);
}
