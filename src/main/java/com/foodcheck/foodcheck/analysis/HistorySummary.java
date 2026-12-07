package com.foodcheck.foodcheck.analysis;

/**
 * 분석기록 요약. 조작 의심은 점수 40 이상(중간 + 높음)이다.
 * 비율은 점수가 있는 기록만 기준으로 계산한다.
 */
public record HistorySummary(long total, long high, long medium, long low) {

    public long scored() {
        return high + medium + low;
    }

    public long suspect() {
        return high + medium;
    }

    public int suspectPercent() {
        return percent(suspect());
    }

    public int percent(long count) {
        return scored() == 0 ? 0 : (int) Math.round(count * 100.0 / scored());
    }
}
