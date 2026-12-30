package com.library.borrow.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "book-service", configuration = FeignConfig.class)
public interface BookClient {

    @GetMapping("/internal/books/{id}")
    ClientDtos.BookInfoDto getBook(@PathVariable("id") Long id);

    @PostMapping("/internal/holds")
    ClientDtos.StockHoldResponseDto holdStock(@RequestBody ClientDtos.StockHoldRequestDto request);

    @PostMapping("/internal/holds/{stockRef}/release")
    ClientDtos.StockHoldResponseDto releaseStock(@PathVariable("stockRef") String stockRef);
}
