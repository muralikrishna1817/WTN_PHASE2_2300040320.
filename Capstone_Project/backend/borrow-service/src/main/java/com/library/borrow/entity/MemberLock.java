package com.library.borrow.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "member_locks")
public class MemberLock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, unique = true)
    private Long memberId;

    public MemberLock() {
    }

    public MemberLock(Long memberId) {
        this.memberId = memberId;
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }
}
