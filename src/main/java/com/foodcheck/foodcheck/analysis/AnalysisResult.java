package com.foodcheck.foodcheck.analysis;

/**
 * 분석 API 응답. 화면은 resultUrl로 이동해 결과를 보여준다.
 * 모델이 점수를 주지 않았으면 score와 level은 null이다.
 */
public record AnalysisResult(long id, Integer score, String level, String resultUrl, int remainingCredits) {
}
