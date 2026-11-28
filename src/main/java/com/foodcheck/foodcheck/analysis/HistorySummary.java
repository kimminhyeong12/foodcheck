package com.foodcheck.foodcheck.analysis;

/** 분석기록 요약. 조작 의심은 점수 40 이상(중간 + 높음)이다. */
public record HistorySummary(long total, long high, long medium, long low) {

    public long suspect() {
        return high + medium;
    }

    public int suspectPercent() {
        return percent(suspect());
    }

    public int percent(long count) {
        return total == 0 ? 0 : (int) Math.round(count * 100.0 / total);
    }
}
