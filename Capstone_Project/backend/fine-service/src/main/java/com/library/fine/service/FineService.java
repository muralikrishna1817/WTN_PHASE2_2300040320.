package com.library.fine.service;

import com.library.fine.dto.*;
import com.library.fine.entity.Fine;
import com.library.fine.entity.FineStatus;
import com.library.fine.exception.ApiException;
import com.library.fine.repository.FineRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class FineService {

    private final FineRepository fineRepository;

    public FineService(FineRepository fineRepository) {
        this.fineRepository = fineRepository;
    }

    @Transactional
    public FineResponse createFineIdempotent(CreateFineRequest request) {
        Optional<Fine> existing = fineRepository.findByLoanId(request.loanId());
        if (existing.isPresent()) {
            return FineResponse.from(existing.get());
        }

        Fine fine = new Fine();
        fine.setLoanId(request.loanId());
        fine.setMemberId(request.memberId());
        fine.setMemberEmail(request.memberEmail());
        fine.setBookTitle(request.bookTitle());
        fine.setOverdueDays(request.overdueDays());
        fine.setAmount(request.amount());
        fine.setStatus(FineStatus.UNPAID);
        return FineResponse.from(fineRepository.save(fine));
    }

    @Transactional(readOnly = true)
    public UnpaidFineSummaryResponse getUnpaidSummary(Long memberId) {
        BigDecimal total = fineRepository.sumAmountByMemberIdAndStatus(memberId, FineStatus.UNPAID);
        return new UnpaidFineSummaryResponse(memberId, total);
    }

    @Transactional(readOnly = true)
    public PagedResponse<FineResponse> getMyFines(Long memberId, Pageable pageable) {
        Page<FineResponse> page = fineRepository.findByMemberId(memberId, pageable)
                .map(FineResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponse<FineResponse> listFines(FineStatus status, Long memberId, Pageable pageable) {
        Page<FineResponse> page = fineRepository.findFiltered(status, memberId, pageable)
                .map(FineResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public FineResponse payFine(Long fineId) {
        Fine fine = fineRepository.findById(fineId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "FINE_NOT_FOUND",
                        "Fine not found with id " + fineId));
        if (fine.getStatus() == FineStatus.PAID) {
            throw new ApiException(HttpStatus.CONFLICT, "FINE_ALREADY_PAID",
                    "Fine " + fineId + " has already been paid");
        }
        fine.setStatus(FineStatus.PAID);
        fine.setPaidAt(Instant.now());
        fine.setPaymentReference("SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        return FineResponse.from(fineRepository.save(fine));
    }

    @Transactional(readOnly = true)
    public FineReportResponse getFineReport() {
        return new FineReportResponse(
                fineRepository.count(),
                fineRepository.countByStatus(FineStatus.UNPAID),
                fineRepository.countByStatus(FineStatus.PAID),
                fineRepository.sumAmountByStatus(FineStatus.UNPAID),
                fineRepository.sumAmountByStatus(FineStatus.PAID)
        );
    }
}
