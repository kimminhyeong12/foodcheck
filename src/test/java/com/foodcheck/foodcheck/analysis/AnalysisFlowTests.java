package com.foodcheck.foodcheck.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodcheck.foodcheck.IntegrationTest;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

/** 점수를 켠 상태(ui.show-score=true)의 분석 흐름 */
@TestPropertySource(properties = "ui.show-score=true")
class AnalysisFlowTests extends IntegrationTest {

    ResultActions analyze(String username, String filename) throws Exception {
        var image = new MockMultipartFile("image", filename, "image/jpeg", imageBytes(800, 600, "jpg"));
        var preview = new MockMultipartFile("preview", "preview.jpg", "image/jpeg", imageBytes(400, 300, "jpg"));
        return mvc.perform(multipart("/api/analyses").file(image).file(preview)
                .with(user(username)).with(csrf()));
    }

    void aiReturns(double score) throws Exception {
        when(predictionClient.predict(any()))
                .thenReturn(new Prediction("forged", score, 800, 600, grayPngDataUrl(800, 600)));
    }

    @Test
    void analysisUsesOneCreditSavesRecordAndShowsResult() throws Exception {
        createMember("tester_1");
        aiReturns(0.724);

        analyze("tester_1", "chicken.jpg")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(72))
                .andExpect(jsonPath("$.level").value("높음"))
                .andExpect(jsonPath("$.remainingCredits").value(4));

        var analysis = analysisRepository.findAll().getFirst();
        assertThat(analysis.getOriginalFilename()).isEqualTo("chicken.jpg");
        assertThat(analysis.getRawScore()).isEqualTo(0.724);

        mvc.perform(get("/analyses/{id}", analysis.getId()).with(user("tester_1")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("조작 가능성 높음")))
                .andExpect(content().string(containsString(">72</span>")));

        // 저장된 히트맵은 저장된 사진과 크기가 같아야 겹쳐 보인다
        var photo = mvc.perform(get("/analyses/{id}/photo", analysis.getId()).with(user("tester_1")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        var heatmap = mvc.perform(get("/analyses/{id}/heatmap", analysis.getId()).with(user("tester_1")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        var photoImage = ImageIO.read(new ByteArrayInputStream(photo));
        var heatmapImage = ImageIO.read(new ByteArrayInputStream(heatmap));
        assertThat(photoImage.getWidth()).isEqualTo(400);
        assertThat(heatmapImage.getWidth()).isEqualTo(photoImage.getWidth());
        assertThat(heatmapImage.getHeight()).isEqualTo(photoImage.getHeight());
    }

    @Test
    void otherMembersCannotSeeRecords() throws Exception {
        createMember("tester_1");
        createMember("tester_2");
        aiReturns(0.3);
        analyze("tester_1", "a.jpg").andExpect(status().isOk());
        long id = analysisRepository.findAll().getFirst().getId();

        mvc.perform(get("/analyses/{id}", id).with(user("tester_2"))).andExpect(status().isNotFound());
        mvc.perform(get("/analyses/{id}/photo", id).with(user("tester_2"))).andExpect(status().isNotFound());
        mvc.perform(post("/analyses/{id}/delete", id).with(user("tester_2")).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(analysisRepository.count()).isEqualTo(1);
    }

    @Test
    void noCreditsReturns402WithoutCallingAi() throws Exception {
        createMember("tester_1");
        aiReturns(0.3);
        for (int i = 0; i < 5; i++) {
            analyze("tester_1", "a.jpg").andExpect(status().isOk());
        }

        analyze("tester_1", "a.jpg")
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.message").value("남은 분석 횟수가 없습니다."));
        assertThat(analysisRepository.count()).isEqualTo(5);
    }

    @Test
    void failedAnalysisRefundsCredit() throws Exception {
        createMember("tester_1");
        when(predictionClient.predict(any())).thenThrow(new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "분석 서버에 연결할 수 없거나 응답이 너무 늦습니다."));

        analyze("tester_1", "a.jpg")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("분석 서버에 연결할 수 없거나 응답이 너무 늦습니다."));

        assertThat(memberRepository.findByUsername("tester_1").orElseThrow().getCredits()).isEqualTo(5);
        assertThat(analysisRepository.count()).isZero();
    }

    @Test
    void brokenHeatmapRefundsCreditWithoutLeakingDetails() throws Exception {
        createMember("tester_1");
        when(predictionClient.predict(any()))
                .thenReturn(new Prediction("forged", 0.5, 1, 1, "not-a-data-url"));

        analyze("tester_1", "a.jpg")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("분석 서버의 히트맵 형식이 올바르지 않습니다."));
        assertThat(memberRepository.findByUsername("tester_1").orElseThrow().getCredits()).isEqualTo(5);
    }

    @Test
    void emptyImageIsRejectedBeforeUsingCredit() throws Exception {
        createMember("tester_1");
        mvc.perform(multipart("/api/analyses").file(new MockMultipartFile("image", new byte[0]))
                        .with(user("tester_1")).with(csrf()))
                .andExpect(status().isBadRequest());
        verify(predictionClient, never()).predict(any());
        assertThat(memberRepository.findByUsername("tester_1").orElseThrow().getCredits()).isEqualTo(5);
    }

    @Test
    void historyFiltersSummarizesAndDeletes() throws Exception {
        createMember("tester_1");
        aiReturns(0.92);
        analyze("tester_1", "high.jpg");
        aiReturns(0.55);
        analyze("tester_1", "medium.jpg");
        aiReturns(0.08);
        analyze("tester_1", "low.jpg");

        mvc.perform(get("/history").with(user("tester_1")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("총 <strong>3</strong>건")))
                .andExpect(content().string(containsString("<strong>67%</strong>")));
        mvc.perform(get("/history").param("filter", "suspect").with(user("tester_1")))
                .andExpect(content().string(containsString("high.jpg")))
                .andExpect(content().string(containsString("medium.jpg")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("low.jpg"))));
        mvc.perform(get("/history").param("filter", "normal").with(user("tester_1")))
                .andExpect(content().string(containsString("총 <strong>1</strong>건")));

        long id = analysisRepository.findAll().getFirst().getId();
        mvc.perform(post("/analyses/{id}/delete", id).with(user("tester_1")).with(csrf()))
                .andExpect(redirectedUrl("/history"));
        assertThat(analysisRepository.count()).isEqualTo(2);
        assertThat(imageRepository.count()).isEqualTo(2);
    }

    @Test
    void recordsWithoutScoreStayOutOfScoreFiltersAndSummary() throws Exception {
        createMember("tester_1");
        aiReturns(0.92);
        analyze("tester_1", "high.jpg");
        when(predictionClient.predict(any()))
                .thenReturn(new Prediction(null, null, 800, 600, grayPngDataUrl(800, 600)));
        analyze("tester_1", "noscore.jpg").andExpect(status().isOk());

        // 점수 높은순에서 점수 없는 기록은 맨 뒤
        String sorted = mvc.perform(get("/history").param("sort", "score").with(user("tester_1")))
                .andReturn().getResponse().getContentAsString();
        assertThat(sorted.indexOf("high.jpg")).isLessThan(sorted.indexOf("noscore.jpg"));
        // 정상 기록에도 들어가지 않고, 요약 비율은 점수가 있는 1건 기준
        mvc.perform(get("/history").param("filter", "normal").with(user("tester_1")))
                .andExpect(content().string(containsString("총 <strong>0</strong>건")));
        mvc.perform(get("/history").with(user("tester_1")))
                .andExpect(content().string(containsString("점수가 있는 1건 기준")))
                .andExpect(content().string(containsString("<strong>100%</strong>")));
    }

    @Test
    void emptyHistoryShowsGuide() throws Exception {
        createMember("tester_1");
        mvc.perform(get("/history").with(user("tester_1")))
                .andExpect(content().string(containsString("아직 분석한 사진이 없어요.")));
    }
}
