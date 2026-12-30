package com.library.borrow.client;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeignConfig {

    @Bean
    public RequestInterceptor serviceTokenRequestInterceptor(
            @Value("${internal.service-token}") String serviceToken) {
        return template -> template.header("X-Service-Token", serviceToken);
    }
}
