package com.foodcheck.foodcheck;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class LayoutTests extends IntegrationTest {

    @Test
    void guestSeesLoginLinksAndCannotAnalyze() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"app-header\"")))
                .andExpect(content().string(containsString("aria-label=\"로그인\"")))
                .andExpect(content().string(containsString("로그인하고 분석하기")))
                .andExpect(content().string(not(containsString("로그아웃"))));
    }

    @Test
    void loggedInUserSeesNameCreditsAndLogout() throws Exception {
        createMember("tester_1");
        mvc.perform(get("/").with(user("tester_1")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>tester_1</strong> 님")))
                .andExpect(content().string(containsString("남은 분석 횟수 <strong>5회</strong>")))
                .andExpect(content().string(containsString("action=\"/logout\"")));
    }

    @Test
    void publicPagesOpenAndMemberPagesNeedLogin() throws Exception {
        for (String path : new String[]{"/about", "/manual", "/privacy", "/login", "/signup"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }

        createMember("tester_1");
        for (String path : new String[]{"/history", "/mypage", "/pro"}) {
            mvc.perform(get(path)).andExpect(redirectedUrl("/login"));
            mvc.perform(get(path).with(user("tester_1"))).andExpect(status().isOk());
        }
    }

    @Test
    void currentMenuIsHighlighted() throws Exception {
        mvc.perform(get("/manual"))
                .andExpect(content().string(containsString("href=\"/manual\" class=\"active\"")));
    }

    @Test
    void unknownPageShowsFriendlyError() throws Exception {
        createMember("tester_1");
        mvc.perform(get("/analyses/999999").with(user("tester_1")))
                .andExpect(status().isNotFound());
    }
}
