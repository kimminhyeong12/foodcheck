package com.foodcheck.foodcheck.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodcheck.foodcheck.IntegrationTest;
import com.foodcheck.foodcheck.analysis.Prediction;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class MypageAndProTests extends IntegrationTest {

    @Test
    void mypageShowsAccountAndCredits() throws Exception {
        createMember("tester_1");
        mvc.perform(get("/mypage").with(user("tester_1")))
                .andExpect(content().string(containsString("tester_1@example.com")))
                .andExpect(content().string(containsString(">5회</p>")))
                .andExpect(content().string(containsString("아직 구독 중인 상품이 없어요")));
    }

    @Test
    void passwordChangeNeedsCurrentPassword() throws Exception {
        createMember("tester_1");
        mvc.perform(post("/mypage/password").with(user("tester_1")).with(csrf())
                        .param("currentPassword", "wrong-one")
                        .param("newPassword", "new-password-1")
                        .param("newPasswordConfirm", "new-password-1"))
                .andExpect(model().attributeHasFieldErrors("passwordForm", "currentPassword"));

        mvc.perform(post("/mypage/password").with(user("tester_1")).with(csrf())
                        .param("currentPassword", PASSWORD)
                        .param("newPassword", "new-password-1")
                        .param("newPasswordConfirm", "new-password-1"))
                .andExpect(redirectedUrl("/mypage"));
        mvc.perform(formLogin("/login").user("tester_1").password("new-password-1"))
                .andExpect(authenticated());
    }

    @Test
    void emailChangeRejectsDuplicates() throws Exception {
        createMember("tester_1");
        createMember("tester_2");
        mvc.perform(post("/mypage/email").with(user("tester_1")).with(csrf())
                        .param("email", "tester_2@example.com").param("currentPassword", PASSWORD))
                .andExpect(model().attributeHasFieldErrors("emailForm", "email"));

        mvc.perform(post("/mypage/email").with(user("tester_1")).with(csrf())
                        .param("email", "new@example.com").param("currentPassword", PASSWORD))
                .andExpect(redirectedUrl("/mypage"));
        assertThat(memberRepository.findByUsername("tester_1").orElseThrow().getEmail())
                .isEqualTo("new@example.com");
    }

    @Test
    void subscribeButtonOnlyShowsComingSoonPopup() throws Exception {
        createMember("tester_1");
        mvc.perform(get("/pro").with(user("tester_1")))
                .andExpect(content().string(containsString("DeliverReal Pro 준비 중이에요")))
                .andExpect(content().string(containsString("data-open-dialog")));

        // 구독 요청 주소가 없어 회원 상태가 바뀌지 않는다
        mvc.perform(post("/pro/subscribe").with(user("tester_1")).with(csrf()).param("agreed", "true"))
                .andExpect(status().isNotFound());
        var member = memberRepository.findByUsername("tester_1").orElseThrow();
        assertThat(member.isPro()).isFalse();
        assertThat(member.getCredits()).isEqualTo(Member.FREE_CREDITS);
    }

    @Test
    void previouslySubscribedMemberCanCancel() throws Exception {
        var member = createMember("tester_1");
        member.startPro(LocalDate.of(2026, 11, 28));
        memberRepository.save(member);

        mvc.perform(post("/pro/cancel").with(user("tester_1")).with(csrf()))
                .andExpect(redirectedUrl("/mypage"));
        member = memberRepository.findByUsername("tester_1").orElseThrow();
        assertThat(member.isPro()).isFalse();
        assertThat(member.getCredits()).isEqualTo(Member.FREE_CREDITS + Member.PRO_MONTHLY_CREDITS);
    }

    @Test
    void deletingAccountRemovesRecordsAndLogsOut() throws Exception {
        createMember("tester_1");
        createMember("tester_2");
        when(predictionClient.predict(any(), any()))
                .thenReturn(new Prediction("forged", 0.5, 10, 10, grayPngDataUrl(10, 10)));
        for (String name : new String[]{"tester_1", "tester_2"}) {
            mvc.perform(multipart("/api/analyses")
                    .file(new MockMultipartFile("image", "a.jpg", "image/jpeg", imageBytes(10, 10, "jpg")))
                    .with(user(name)).with(csrf()));
        }

        mvc.perform(post("/mypage/delete").with(user("tester_1")).with(csrf())
                        .param("currentPassword", "wrong").param("confirmed", "true"))
                .andExpect(model().attributeHasFieldErrors("deleteForm", "currentPassword"));
        assertThat(memberRepository.existsByUsername("tester_1")).isTrue();

        mvc.perform(post("/mypage/delete").with(user("tester_1")).with(csrf())
                        .param("currentPassword", PASSWORD).param("confirmed", "true"))
                .andExpect(redirectedUrl("/?accountDeleted"));
        assertThat(memberRepository.existsByUsername("tester_1")).isFalse();
        assertThat(analysisRepository.count()).isEqualTo(1);
        assertThat(imageRepository.count()).isEqualTo(1);
    }
}
