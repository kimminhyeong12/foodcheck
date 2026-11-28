package com.foodcheck.foodcheck.analysis;

import com.foodcheck.foodcheck.member.Member;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {
    Optional<Analysis> findByIdAndMember(Long id, Member member);

    Page<Analysis> findByMember(Member member, Pageable pageable);

    Page<Analysis> findByMemberAndScoreGreaterThanEqual(Member member, int score, Pageable pageable);

    Page<Analysis> findByMemberAndScoreLessThan(Member member, int score, Pageable pageable);

    long countByMember(Member member);

    long countByMemberAndScoreGreaterThanEqual(Member member, int score);

    long countByMemberAndScoreLessThan(Member member, int score);

    @Modifying
    @Query("delete from Analysis a where a.member = :member")
    void deleteAllByMember(Member member);
}
