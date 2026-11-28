package com.foodcheck.foodcheck.analysis;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 분석기록의 이미지. 목록 조회 때 큰 데이터를 함께 읽지 않도록 Analysis와 테이블을 나눈다.
 * 원본 대신 축소한 사진만 저장한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnalysisImage {
    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private Analysis analysis;

    /** 긴 변 최대 1280px JPEG */
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] photo;

    /** photo와 같은 크기의 흑백 PNG. 밝을수록 의심 */
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] heatmap;

    /** 목록용 작은 JPEG */
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] thumbnail;

    public AnalysisImage(Analysis analysis, byte[] photo, byte[] heatmap, byte[] thumbnail) {
        this.analysis = analysis;
        this.photo = photo;
        this.heatmap = heatmap;
        this.thumbnail = thumbnail;
    }
}
