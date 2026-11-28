package com.foodcheck.foodcheck.member;

import com.foodcheck.foodcheck.analysis.AnalysisService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class MypageController {
    private final MemberService memberService;
    private final AnalysisService analysisService;
    private final TransactionTemplate transaction;

    public MypageController(MemberService memberService, AnalysisService analysisService,
                            TransactionTemplate transaction) {
        this.memberService = memberService;
        this.analysisService = analysisService;
        this.transaction = transaction;
    }

    @GetMapping("/mypage")
    public String mypage(Principal principal, Model model) {
        model.addAttribute("menu", "mypage");
        model.addAttribute("member", memberService.get(principal.getName()));
        addFormsIfMissing(model);
        return "mypage";
    }

    @PostMapping("/mypage/email")
    public String changeEmail(Principal principal,
                              @Valid @ModelAttribute("emailForm") EmailChangeForm form, BindingResult result,
                              Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                memberService.changeEmail(principal.getName(), form.getEmail(), form.getCurrentPassword());
                redirect.addFlashAttribute("message", "이메일을 변경했습니다.");
                return "redirect:/mypage";
            } catch (WrongPasswordException e) {
                result.rejectValue("currentPassword", "wrong", e.getMessage());
            } catch (DuplicateMemberException e) {
                result.rejectValue("email", "duplicate", e.getMessage());
            }
        }
        model.addAttribute("openSection", "email");
        return mypage(principal, model);
    }

    @PostMapping("/mypage/password")
    public String changePassword(Principal principal,
                                 @Valid @ModelAttribute("passwordForm") PasswordChangeForm form, BindingResult result,
                                 Model model, RedirectAttributes redirect) {
        if (form.getNewPassword() != null && !form.getNewPassword().equals(form.getNewPasswordConfirm())) {
            result.rejectValue("newPasswordConfirm", "mismatch", "새 비밀번호가 일치하지 않습니다.");
        }
        if (!result.hasErrors()) {
            try {
                memberService.changePassword(principal.getName(), form.getCurrentPassword(), form.getNewPassword());
                redirect.addFlashAttribute("message", "비밀번호를 변경했습니다.");
                return "redirect:/mypage";
            } catch (WrongPasswordException e) {
                result.rejectValue("currentPassword", "wrong", e.getMessage());
            }
        }
        model.addAttribute("openSection", "password");
        return mypage(principal, model);
    }

    @PostMapping("/mypage/delete")
    public String deleteAccount(Principal principal,
                                @Valid @ModelAttribute("deleteForm") DeleteAccountForm form, BindingResult result,
                                Model model, HttpServletRequest request) throws ServletException {
        if (!result.hasErrors()) {
            var member = memberService.get(principal.getName());
            try {
                memberService.checkPassword(member, form.getCurrentPassword());
                // 기록과 회원 정보를 한 번에 지워 일부만 남지 않게 한다
                transaction.executeWithoutResult(status -> {
                    analysisService.deleteAllOf(member);
                    memberService.delete(member);
                });
                request.logout();
                return "redirect:/?accountDeleted";
            } catch (WrongPasswordException e) {
                result.rejectValue("currentPassword", "wrong", e.getMessage());
            }
        }
        model.addAttribute("openSection", "delete");
        return mypage(principal, model);
    }

    private static void addFormsIfMissing(Model model) {
        if (!model.containsAttribute("emailForm")) {
            model.addAttribute("emailForm", new EmailChangeForm());
        }
        if (!model.containsAttribute("passwordForm")) {
            model.addAttribute("passwordForm", new PasswordChangeForm());
        }
        if (!model.containsAttribute("deleteForm")) {
            model.addAttribute("deleteForm", new DeleteAccountForm());
        }
    }
}
