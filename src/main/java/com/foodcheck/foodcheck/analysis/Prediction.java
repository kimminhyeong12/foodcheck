package com.foodcheck.foodcheck.analysis;

import java.util.List;

/**
 * 분석 서버 응답. 모델이 점수를 주지 않으면 prediction과 forgedScore는 null이다.
 *
 * @param cropBox  모델에 넣은 영역 (left, top, right, bottom) 픽셀. 회전을 적용한 원본 사진 기준
 * @param usedFull 선택 영역이 커서(또는 선택하지 않아서) 사진 전체로 분석했는지
 */
public record Prediction(String prediction, Double forgedScore, int width, int height, String heatmapDataUrl,
                         List<Integer> cropBox, Boolean usedFull) {

    /** 영역 정보가 없는 응답 (사진 전체 분석) */
    public Prediction(String prediction, Double forgedScore, int width, int height, String heatmapDataUrl) {
        this(prediction, forgedScore, width, height, heatmapDataUrl, null, null);
    }
}
