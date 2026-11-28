package com.foodcheck.foodcheck.member;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {
    Optional<Member> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    /** 남은 횟수가 있을 때만 1회 차감한다. 동시에 요청해도 0 아래로 내려가지 않는다. */
    @Modifying(clearAutomatically = true)
    @Query("update Member m set m.credits = m.credits - 1 where m.id = :id and m.credits > 0")
    int useCredit(Long id);

    @Modifying(clearAutomatically = true)
    @Query("update Member m set m.credits = m.credits + 1 where m.id = :id")
    int refundCredit(Long id);
}
