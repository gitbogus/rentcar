package com.example.rentcompare.config;

import com.example.rentcompare.provider.ProviderProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@ConfigurationProperties("app")
public record AppProperties(
        Compare compare,
        Seed seed,
        /** 설정하면 해당 시각으로 고정된 시계를 사용 (테스트용) */
        LocalDateTime fixedNow,
        List<ProviderProperties> providers) {

    public record Compare(
            Duration providerTimeout,
            /** false 면 업체별 latency 지연 흉내를 끈다 (대량 테스트용) */
            @DefaultValue("true") boolean simulateLatency) {
    }

    public record Seed(boolean enabled, int vehicles, int maxReservationsPerVehicle, long randomSeed) {
    }
}
