package com.library.borrow.repository;

import com.library.borrow.entity.MemberLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MemberLockRepository extends JpaRepository<MemberLock, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MemberLock m WHERE m.memberId = :memberId")
    Optional<MemberLock> findByMemberIdForUpdate(@Param("memberId") Long memberId);
}
