package com.foodcheck.foodcheck.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodcheck.foodcheck.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AuthTests extends IntegrationTest {

    MockHttpServletRequestBuilder signup(String username, String email,
                                         String password, String confirm, boolean agreed) {
        return post("/signup").with(csrf())
                .param("username", username)
                .param("email", email)
                .param("password", password)
                .param("passwordConfirm", confirm)
                .param("agreed", String.valueOf(agreed));
    }

    @Test
    void signupStoresHashedPasswordGivesFreeCreditsAndAllowsLogin() throws Exception {
        mvc.perform(signup("tester_1", "tester@example.com", "password123", "password123", true))
                .andExpect(redirectedUrl("/login?signup"));

        var member = memberRepository.findByUsername("tester_1").orElseThrow();
        assertThat(member.getPasswordHash()).startsWith("{bcrypt}").doesNotContain("password123");
        assertThat(member.getCredits()).isEqualTo(Member.FREE_CREDITS);

        mvc.perform(formLogin("/login").user("tester_1").password("password123"))
                .andExpect(authenticated().withUsername("tester_1"));
        mvc.perform(formLogin("/login").user("tester_1").password("wrong-password"))
                .andExpect(unauthenticated());
    }

    @Test
    void signupRejectsInvalidInputAndDuplicates() throws Exception {
        mvc.perform(signup("AB", "not-email", "short", "different", false))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors(
                        "form", "username", "email", "password", "passwordConfirm", "agreed"));

        mvc.perform(signup("tester_1", "tester@example.com", "password123", "password123", true));
        mvc.perform(signup("tester_1", "other@example.com", "password123", "password123", true))
                .andExpect(model().attributeHasFieldErrors("form", "username"));
        mvc.perform(signup("tester_2", "tester@example.com", "password123", "password123", true))
                .andExpect(model().attributeHasFieldErrors("form", "email"));
        assertThat(memberRepository.count()).isEqualTo(1);
    }

    @Test
    void analysisApiNeedsLoginAndCsrf() throws Exception {
        mvc.perform(multipart("/api/analyses").file("image", new byte[]{1}).with(csrf()))
                .andExpect(status().isUnauthorized());
        createMember("tester_1");
        mvc.perform(multipart("/api/analyses").file("image", new byte[]{1})
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors.user("tester_1")))
                .andExpect(status().isForbidden());
    }
}
