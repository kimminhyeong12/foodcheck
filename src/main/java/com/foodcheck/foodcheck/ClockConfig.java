package com.foodcheck.foodcheck;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {
    // 다음 결제일 같은 날짜 계산을 한국 시간 기준으로 하고, 테스트에서 바꿀 수 있게 한다
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
