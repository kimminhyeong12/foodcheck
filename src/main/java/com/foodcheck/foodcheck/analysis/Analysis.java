package com.foodcheck.foodcheck.analysis;

import com.foodcheck.foodcheck.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(indexes = @Index(name = "idx_analysis_member_created", columnList = "member_id, createdAt"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Analysis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(length = 255)
    private String originalFilename;

    /** 화면에 보여주는 0~100 점수. 모델이 점수를 주지 않으면 null */
    private Integer score;

    /** 모델이 돌려준 원래 값 (0~1). 모델이 점수를 주지 않으면 null */
    private Double rawScore;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public Analysis(Member member, String originalFilename, Double rawScore, LocalDateTime createdAt) {
        this.member = member;
        this.originalFilename = originalFilename;
        this.rawScore = rawScore;
        this.score = rawScore == null ? null : toScore(rawScore);
        this.createdAt = createdAt;
    }

    static int toScore(double rawScore) {
        double clamped = Math.max(0, Math.min(1, rawScore));
        return (int) Math.round(clamped * 100);
    }

    public boolean hasScore() {
        return score != null;
    }

    /** 점수가 없으면 null */
    public ScoreLevel getLevel() {
        return score == null ? null : ScoreLevel.of(score);
    }

    public String getDisplayName() {
        return originalFilename == null || originalFilename.isBlank() ? "이름 없는 사진" : originalFilename;
    }
}
