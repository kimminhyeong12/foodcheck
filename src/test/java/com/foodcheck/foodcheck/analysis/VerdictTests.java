package com.foodcheck.foodcheck.analysis;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodcheck.foodcheck.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

/** 판별 문구를 켠 상태(ui.show-verdict=true, 임계값 0.5) */
@TestPropertySource(properties = "ui.show-verdict=true")
class VerdictTests extends IntegrationTest {

    ResultActions resultFor(Double score) throws Exception {
        createMember("tester_1");
        when(predictionClient.predict(any(), any())).thenReturn(new Prediction(
                score == null ? null : "forged", score, 800, 600, grayPngDataUrl(800, 600)));
        var image = new MockMultipartFile("image", "a.jpg", "image/jpeg", imageBytes(800, 600, "jpg"));
        mvc.perform(multipart("/api/analyses").file(image).with(user("tester_1")).with(csrf()))
                .andExpect(status().isOk());
        long id = analysisRepository.findAll().getFirst().getId();
        return mvc.perform(get("/analyses/{id}", id).with(user("tester_1"))).andExpect(status().isOk());
    }

    @Test
    void highScoreShowsSuspectedMessageWithScore() throws Exception {
        resultFor(0.8237)
                .andExpect(content().string(containsString("편집 의심 신호가 감지됐습니다.")))
                .andExpect(content().string(containsString("선택한 영역의 히트맵을 원본과 비교해 주세요.")))
                .andExpect(content().string(containsString("<strong>0.82</strong>")))
                .andExpect(content().string(containsString("보정된 확률이 아니며, 실제 사진에서도 높게 나올 수 있습니다.")))
                .andExpect(content().string(not(containsString("score-number"))))
                .andExpect(content().string(not(containsString("모델 반응 영역입니다."))));
    }

    @Test
    void thresholdItselfCountsAsSuspected() throws Exception {
        resultFor(0.5).andExpect(content().string(containsString("편집 의심 신호가 감지됐습니다.")));
    }

    @Test
    void lowScoreShowsNoSignalMessageWithoutScore() throws Exception {
        resultFor(0.3)
                .andExpect(content().string(containsString("뚜렷한 편집 의심 신호가 감지되지 않았습니다.")))
                .andExpect(content().string(containsString("실제 사진임을 보증하는 결과는 아닙니다.")))
                .andExpect(content().string(not(containsString("모델 판별 점수:"))))
                .andExpect(content().string(not(containsString("편집 의심 신호가 감지됐습니다."))));
    }

    @Test
    void withoutScoreFallsBackToHeatmapNotice() throws Exception {
        resultFor(null)
                .andExpect(content().string(containsString("모델 반응 영역입니다.")))
                .andExpect(content().string(not(containsString("verdict-title"))));
    }
}
