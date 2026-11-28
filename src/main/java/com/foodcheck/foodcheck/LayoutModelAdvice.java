package com.foodcheck.foodcheck;

import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class LayoutModelAdvice {
    @ModelAttribute("loginUsername")
    public String loginUsername(Principal principal) {
        return principal == null ? null : principal.getName();
    }
}