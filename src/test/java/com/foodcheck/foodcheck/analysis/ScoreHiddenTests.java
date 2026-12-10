package com.foodcheck.foodcheck.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodcheck.foodcheck.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** 기본 설정(ui.show-score=false): 히트맵만 보여주고 점수는 숨긴다. */
class ScoreHiddenTests extends IntegrationTest {

    ResultActions analyze(String filename, Double score) throws Exception {
        when(predictionClient.predict(any(), any())).thenReturn(new Prediction(
                score == null ? null : "forged", score, 800, 600, grayPngDataUrl(800, 600)));
        var image = new MockMultipartFile("image", filename, "image/jpeg", imageBytes(800, 600, "jpg"));
        return mvc.perform(multipart("/api/analyses").file(image).with(user("tester_1")).with(csrf()));
    }

    @Test
    void modelWithoutScoreSavesRecordAndShowsHeatmapNotice() throws Exception {
        createMember("tester_1");

        analyze("chicken.jpg", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").doesNotExist())
                .andExpect(jsonPath("$.level").doesNotExist())
                .andExpect(jsonPath("$.remainingCredits").value(4));

        var analysis = analysisRepository.findAll().getFirst();
        assertThat(analysis.getScore()).isNull();
        assertThat(analysis.getRawScore()).isNull();

        mvc.perform(get("/analyses/{id}", analysis.getId()).with(user("tester_1")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("모델 반응 영역입니다.")))
                .andExpect(content().string(containsString("모델 반응 정도 (히트맵)")))
                .andExpect(content().string(not(containsString("조작 가능성 낮음"))))
                .andExpect(content().string(not(containsString("score-number"))));
    }

    @Test
    void scoreFromServerIsStoredButNotShown() throws Exception {
        createMember("tester_1");
        analyze("a.jpg", 0.9).andExpect(status().isOk());
        var analysis = analysisRepository.findAll().getFirst();
        assertThat(analysis.getScore()).isEqualTo(90);

        mvc.perform(get("/analyses/{id}", analysis.getId()).with(user("tester_1")))
                .andExpect(content().string(containsString("모델 반응 영역입니다.")))
                .andExpect(content().string(not(containsString(">90</span>"))));
    }

    @Test
    void historyHidesScoreFiltersSortAndSummary() throws Exception {
        createMember("tester_1");
        analyze("a.jpg", null);
        analyze("b.jpg", 0.9);

        // 점수 필터를 주소로 보내도 무시하고 전체를 보여준다
        mvc.perform(get("/history").param("filter", "normal").param("sort", "score").with(user("tester_1")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("총 <strong>2</strong>건")))
                .andExpect(content().string(not(containsString("조작 의심 기록"))))
                .andExpect(content().string(not(containsString("점수 높은순"))))
                .andExpect(content().string(not(containsString("분석 결과 요약"))))
                .andExpect(content().string(not(containsString("90%"))));
    }
}
