package com.foodcheck.foodcheck.analysis;

/** 분석기록 탭 */
public enum HistoryFilter {
    ALL("전체 기록"),
    SUSPECT("조작 의심 기록"),
    NORMAL("정상 기록");

    private final String label;

    HistoryFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String getParam() {
        return name().toLowerCase();
    }

    public static HistoryFilter from(String value) {
        for (HistoryFilter filter : values()) {
            if (filter.getParam().equals(value)) {
                return filter;
            }
        }
        return ALL;
    }
}
