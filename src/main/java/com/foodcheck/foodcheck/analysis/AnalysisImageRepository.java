package com.foodcheck.foodcheck.analysis;

import com.foodcheck.foodcheck.member.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AnalysisImageRepository extends JpaRepository<AnalysisImage, Long> {
    @Modifying
    @Query("delete from AnalysisImage i where i.id in (select a.id from Analysis a where a.member = :member)")
    void deleteAllByMember(Member member);
}
