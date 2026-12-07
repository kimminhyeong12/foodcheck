package com.foodcheck.foodcheck.analysis;

/**
 * 분석 서버 응답. 점수를 끈 모델은 prediction과 forgedScore를 null로 보낸다.
 */
public record Prediction(
        String prediction,
        Double forgedScore,
        int width,
        int height,
        String heatmapDataUrl
) {
}
