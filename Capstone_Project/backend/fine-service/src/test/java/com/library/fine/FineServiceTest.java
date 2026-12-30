package com.library.fine;

import com.library.fine.dto.CreateFineRequest;
import com.library.fine.dto.FineResponse;
import com.library.fine.entity.FineStatus;
import com.library.fine.exception.ApiException;
import com.library.fine.repository.FineRepository;
import com.library.fine.service.FineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class FineServiceTest {

    @Autowired
    private FineService fineService;

    @Autowired
    private FineRepository fineRepository;

    @BeforeEach
    void setUp() {
        fineRepository.deleteAll();
    }

    @Test
    void createFineIsIdempotentByLoanIdAndPayUpdatesUnpaidTotal() {
        CreateFineRequest req = new CreateFineRequest(
                100L, 3L, "alice@library.com", "Clean Code", 5, new BigDecimal("25.00"));

        FineResponse first = fineService.createFineIdempotent(req);
        FineResponse second = fineService.createFineIdempotent(req);

        assertThat(first.id()).isEqualTo(second.id());
        assertThat(fineRepository.count()).isEqualTo(1);
        assertThat(fineService.getUnpaidSummary(3L).unpaidTotal()).isEqualByComparingTo("25.00");

        FineResponse paid = fineService.payFine(first.id());
        assertThat(paid.status()).isEqualTo(FineStatus.PAID);
        assertThat(paid.paymentReference()).startsWith("SIM-");
        assertThat(fineService.getUnpaidSummary(3L).unpaidTotal()).isEqualByComparingTo("0.00");

        assertThatThrownBy(() -> fineService.payFine(first.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
