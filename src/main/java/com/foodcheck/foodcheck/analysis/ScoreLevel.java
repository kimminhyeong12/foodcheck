package com.foodcheck.foodcheck.analysis;

/** 조작 의심 점수(0~100)의 단계. 모든 화면이 이 기준을 함께 쓴다. */
public enum ScoreLevel {
    LOW("낮음", "low", 0),
    MEDIUM("중간", "medium", 40),
    HIGH("높음", "high", 70);

    private final String label;
    private final String cssClass;
    private final int minScore;

    ScoreLevel(String label, String cssClass, int minScore) {
        this.label = label;
        this.cssClass = cssClass;
        this.minScore = minScore;
    }

    public static ScoreLevel of(int score) {
        if (score >= HIGH.minScore) {
            return HIGH;
        }
        return score >= MEDIUM.minScore ? MEDIUM : LOW;
    }

    public String getLabel() {
        return label;
    }

    /** 예: "조작 가능성 높음" */
    public String getTitle() {
        return "조작 가능성 " + label;
    }

    public String getCssClass() {
        return cssClass;
    }

    public int getMinScore() {
        return minScore;
    }
}
