package com.foodcheck.foodcheck;

import com.foodcheck.foodcheck.member.MemberService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
    private final MemberService memberService;

    public PageController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping("/")
    public String home(Principal principal, Model model) {
        model.addAttribute("menu", "home");
        if (principal != null) {
            model.addAttribute("credits", memberService.get(principal.getName()).getCredits());
        }
        return "home";
    }

    @GetMapping("/about")
    public String about(Model model) {
        model.addAttribute("menu", "about");
        return "about";
    }

    @GetMapping("/manual")
    public String manual(Model model) {
        model.addAttribute("menu", "manual");
        return "manual";
    }

    @GetMapping("/privacy")
    public String privacy(Model model) {
        model.addAttribute("menu", "privacy");
        return "privacy";
    }
}
