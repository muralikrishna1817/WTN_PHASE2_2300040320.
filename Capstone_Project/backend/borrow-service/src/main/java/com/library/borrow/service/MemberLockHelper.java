package com.library.borrow.service;

import com.library.borrow.entity.MemberLock;
import com.library.borrow.repository.MemberLockRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberLockHelper {

    private final MemberLockRepository memberLockRepository;

    public MemberLockHelper(MemberLockRepository memberLockRepository) {
        this.memberLockRepository = memberLockRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void ensureLockRowExists(Long memberId) {
        if (memberLockRepository.findByMemberIdForUpdate(memberId).isEmpty()) {
            try {
                memberLockRepository.saveAndFlush(new MemberLock(memberId));
            } catch (DataIntegrityViolationException ignored) {
                // Another concurrent transaction already inserted the lock row for this member
            }
        }
    }
}
