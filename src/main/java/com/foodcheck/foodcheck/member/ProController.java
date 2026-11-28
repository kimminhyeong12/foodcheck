package com.foodcheck.foodcheck.member;

import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 구독 안내 화면. 결제 기능은 아직 없어서 구독하기 버튼은 안내 팝업만 띄운다.
 * 해지는 예전에 데모로 구독된 계정을 위해 남겨 둔다.
 */
@Controller
public class ProController {
    static final int MONTHLY_PRICE = 9_900;

    private final MemberService memberService;
    private final Clock clock;

    public ProController(MemberService memberService, Clock clock) {
        this.memberService = memberService;
        this.clock = clock;
    }

    @GetMapping("/pro")
    public String pro(Principal principal, Model model) {
        model.addAttribute("menu", "pro");
        model.addAttribute("member", memberService.get(principal.getName()));
        model.addAttribute("price", MONTHLY_PRICE);
        model.addAttribute("proCredits", Member.PRO_MONTHLY_CREDITS);
        model.addAttribute("nextBillingDate", LocalDate.now(clock).plusMonths(1));
        return "pro";
    }

    @PostMapping("/pro/cancel")
    public String cancel(Principal principal, RedirectAttributes redirect) {
        memberService.cancelPro(principal.getName());
        redirect.addFlashAttribute("message", "구독을 해지했습니다. 남은 분석 횟수는 그대로 사용할 수 있어요.");
        return "redirect:/mypage";
    }
}
