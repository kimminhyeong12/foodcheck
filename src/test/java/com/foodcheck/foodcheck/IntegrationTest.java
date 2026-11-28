package com.foodcheck.foodcheck;

import com.foodcheck.foodcheck.analysis.AnalysisImageRepository;
import com.foodcheck.foodcheck.analysis.AnalysisRepository;
import com.foodcheck.foodcheck.analysis.PredictionClient;
import com.foodcheck.foodcheck.member.Member;
import com.foodcheck.foodcheck.member.MemberRepository;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 통합 테스트 공통 설정. 분석 서버는 가짜로 바꾸고, 테스트마다 DB를 비운다. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {
    protected static final String PASSWORD = "password123";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected MemberRepository memberRepository;

    @Autowired
    protected AnalysisRepository analysisRepository;

    @Autowired
    protected AnalysisImageRepository imageRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @MockitoBean
    protected PredictionClient predictionClient;

    @BeforeEach
    void clearDatabase() {
        imageRepository.deleteAll();
        analysisRepository.deleteAll();
        memberRepository.deleteAll();
    }

    protected Member createMember(String username) {
        return memberRepository.save(new Member(username, username + "@example.com",
                passwordEncoder.encode(PASSWORD)));
    }

    protected static byte[] imageBytes(int width, int height, String format) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(Color.ORANGE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    protected static String grayPngDataUrl(int width, int height) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        var g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillOval(width / 4, height / 4, width / 2, height / 2);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }
}
