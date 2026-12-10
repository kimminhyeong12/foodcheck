package com.foodcheck.foodcheck.analysis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 결과 화면에 판별 문구("편집 의심 신호가 감지됐습니다" 등)를 보여줄지 정하는 스위치 (ui.show-verdict).
 * 점수를 퍼센트로 보여주는 ui.show-score와 별개다. 분석 서버가 점수를 보내야(SCORE_ENABLED=true) 나타난다.
 */
@Component
public class VerdictDisplay {
    private final boolean enabled;
    private final double threshold;

    public VerdictDisplay(@Value("${ui.show-verdict:false}") boolean enabled,
                          @Value("${ui.verdict-threshold:0.5}") double threshold) {
        this.enabled = enabled;
        this.threshold = threshold;
    }

    public boolean enabled() {
        return enabled;
    }

    /** 모델 판별 점수(0~1)가 이 값 이상이면 편집 의심으로 본다 */
    public double threshold() {
        return threshold;
    }
}
