package com.foodcheck.foodcheck;

import com.foodcheck.foodcheck.analysis.ScoreDisplay;
import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class LayoutModelAdvice {
    private final ScoreDisplay scoreDisplay;

    public LayoutModelAdvice(ScoreDisplay scoreDisplay) {
        this.scoreDisplay = scoreDisplay;
    }

    @ModelAttribute("loginUsername")
    public String loginUsername(Principal principal) {
        return principal == null ? null : principal.getName();
    }

    @ModelAttribute("showScore")
    public boolean showScore() {
        return scoreDisplay.enabled();
    }
}
