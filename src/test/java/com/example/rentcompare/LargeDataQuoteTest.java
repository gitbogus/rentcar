package com.example.rentcompare;

import com.example.rentcompare.compare.ComparisonResult;
import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.compare.SortOption;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.Region;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 대량 데이터(차량 5만 대, 예약 약 50만 건)로 무작위 견적 조건 500개를 만들어
 * 모든 결과를 독립 SQL과 대조한다. 실행: mvn test -Plarge
 */
@Tag("large")
@SpringBootTest(properties = {
        "app.seed.vehicles=50000",
        "app.seed.max-reservations-per-vehicle=20",
        "app.compare.simulate-latency=false",
        "app.compare.provider-timeout=30s"
})
@ActiveProfiles("test")
class LargeDataQuoteTest {

    private static final int SCENARIOS = 500;

    @Autowired QuoteComparisonService service;
    @Autowired JdbcTemplate jdbc;

    @Test
    void randomizedScenariosMatchDatabase() {
        long reservations = jdbc.queryForObject("SELECT COUNT(*) FROM reservation", Long.class);
        assertThat(reservations).isGreaterThan(400_000);

        Random rnd = new Random(2026);
        LocalDateTime now = LocalDateTime.parse("2026-12-01T09:00");
        List<Long> latencies = new ArrayList<>();

        for (int i = 0; i < SCENARIOS; i++) {
            Region region = Region.values()[rnd.nextInt(Region.values().length)];
            CarClass carClass = rnd.nextInt(4) == 0 ? null : CarClass.values()[rnd.nextInt(CarClass.values().length)];
            LocalDateTime pickup = now.plusHours(1 + rnd.nextInt(24 * 60));
            LocalDateTime ret = pickup.plusHours(1 + rnd.nextInt(24 * 14));
            SortOption sort = SortOption.values()[rnd.nextInt(SortOption.values().length)];
            QuoteRequest req = new QuoteRequest(region, pickup, ret, carClass);

            long start = System.nanoTime();
            ComparisonResult result = service.compare(req, sort);
            latencies.add((System.nanoTime() - start) / 1_000_000);

            DataInvariants.verify(jdbc, result);
        }

        latencies.sort(Long::compare);
        System.out.printf("[large] 예약 %,d건, 시나리오 %d개, p50=%dms p95=%dms max=%dms%n",
                reservations, SCENARIOS,
                latencies.get(SCENARIOS / 2), latencies.get(SCENARIOS * 95 / 100), latencies.getLast());
    }
}
