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

    /*
     * 실제로 모델에 넣은 영역. 사진 크기에 대한 0~1 비율이라 저장 사진을 줄여도 위치가 맞는다.
     * 영역을 고르지 않은 분석과 이전 기록은 모두 null
     */
    private Double cropX;
    private Double cropY;
    private Double cropWidth;
    private Double cropHeight;

    /** 선택 영역이 커서 사진 전체로 분석했는지. 영역을 고르지 않았으면 null */
    private Boolean usedFull;

    public Analysis(Member member, String originalFilename, Double rawScore, LocalDateTime createdAt) {
        this.member = member;
        this.originalFilename = originalFilename;
        this.rawScore = rawScore;
        this.score = rawScore == null ? null : toScore(rawScore);
        this.createdAt = createdAt;
    }

    /** 분석 서버가 알려준 영역(픽셀)을 사진 크기에 대한 비율로 저장한다 */
    void recordRegion(Prediction prediction) {
        var box = prediction.cropBox();
        if (box == null || box.size() != 4 || prediction.width() <= 0 || prediction.height() <= 0) {
            return;
        }
        double width = prediction.width();
        double height = prediction.height();
        this.cropX = box.get(0) / width;
        this.cropY = box.get(1) / height;
        this.cropWidth = (box.get(2) - box.get(0)) / width;
        this.cropHeight = (box.get(3) - box.get(1)) / height;
        this.usedFull = Boolean.TRUE.equals(prediction.usedFull());
    }

    /** 사용자가 고른 영역을 확대해 분석했으면 true (결과 화면에 테두리를 그린다) */
    public boolean isRegionAnalyzed() {
        return cropX != null && !Boolean.TRUE.equals(usedFull);
    }

    /** 영역을 골랐지만 너무 커서 사진 전체로 분석했으면 true (안내 문구를 보여준다) */
    public boolean isRegionLimited() {
        return cropX != null && Boolean.TRUE.equals(usedFull);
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
