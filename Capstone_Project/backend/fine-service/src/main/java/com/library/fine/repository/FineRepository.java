package com.library.fine.repository;

import com.library.fine.entity.Fine;
import com.library.fine.entity.FineStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface FineRepository extends JpaRepository<Fine, Long> {

    Optional<Fine> findByLoanId(Long loanId);

    Page<Fine> findByMemberId(Long memberId, Pageable pageable);

    @Query("""
            SELECT f FROM Fine f
            WHERE (:status IS NULL OR f.status = :status)
              AND (:memberId IS NULL OR f.memberId = :memberId)
            """)
    Page<Fine> findFiltered(
            @Param("status") FineStatus status,
            @Param("memberId") Long memberId,
            Pageable pageable);

    @Query("SELECT COALESCE(SUM(f.amount), 0) FROM Fine f WHERE f.memberId = :memberId AND f.status = :status")
    BigDecimal sumAmountByMemberIdAndStatus(@Param("memberId") Long memberId, @Param("status") FineStatus status);

    @Query("SELECT COALESCE(SUM(f.amount), 0) FROM Fine f WHERE f.status = :status")
    BigDecimal sumAmountByStatus(@Param("status") FineStatus status);

    long countByStatus(FineStatus status);
}
