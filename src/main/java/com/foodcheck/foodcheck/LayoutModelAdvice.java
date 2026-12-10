package com.foodcheck.foodcheck;

import com.foodcheck.foodcheck.analysis.ScoreDisplay;
import com.foodcheck.foodcheck.analysis.VerdictDisplay;
import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class LayoutModelAdvice {
    private final ScoreDisplay scoreDisplay;
    private final VerdictDisplay verdictDisplay;

    public LayoutModelAdvice(ScoreDisplay scoreDisplay, VerdictDisplay verdictDisplay) {
        this.scoreDisplay = scoreDisplay;
        this.verdictDisplay = verdictDisplay;
    }

    @ModelAttribute("loginUsername")
    public String loginUsername(Principal principal) {
        return principal == null ? null : principal.getName();
    }

    @ModelAttribute("showScore")
    public boolean showScore() {
        return scoreDisplay.enabled();
    }

    @ModelAttribute("showVerdict")
    public boolean showVerdict() {
        return verdictDisplay.enabled();
    }

    @ModelAttribute("verdictThreshold")
    public double verdictThreshold() {
        return verdictDisplay.threshold();
    }
}
