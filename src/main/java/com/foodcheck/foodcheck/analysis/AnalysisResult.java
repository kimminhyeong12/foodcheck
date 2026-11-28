package com.foodcheck.foodcheck.analysis;

/** 분석 API 응답. 화면은 resultUrl로 이동해 결과를 보여준다. */
public record AnalysisResult(long id, int score, String level, String resultUrl, int remainingCredits) {
}
