package com.library.borrow.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "fine-service", configuration = FeignConfig.class)
public interface FineClient {

    @GetMapping("/internal/fines/member/{memberId}/unpaid-total")
    ClientDtos.UnpaidFineSummaryDto getUnpaidTotal(@PathVariable("memberId") Long memberId);

    @PostMapping("/internal/fines")
    ClientDtos.FineDto createFine(@RequestBody ClientDtos.CreateFineRequestDto request);
}
