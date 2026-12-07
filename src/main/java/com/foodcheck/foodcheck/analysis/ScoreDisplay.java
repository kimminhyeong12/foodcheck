package com.foodcheck.foodcheck.analysis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 화면에 조작 점수를 보여줄지 정하는 스위치 (ui.show-score).
 * 지금 모델은 점수가 의미 없어(개발 검증 AUROC 49%) 기본으로 끈다.
 * 점수를 믿을 만한 모델로 바꾸면 true로 켠다.
 */
@Component
public class ScoreDisplay {
    private final boolean enabled;

    public ScoreDisplay(@Value("${ui.show-score:false}") boolean enabled) {
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }
}
