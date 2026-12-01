package com.example.rentcompare;

import com.example.rentcompare.provider.PriceBreakdown;
import com.example.rentcompare.provider.PricingPolicy;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PricingPolicyTest {

    // 주말 30% 할증, 7일 이상 10% 할인, 보험 1일 10,000원
    private final PricingPolicy policy =
            new PricingPolicy(new BigDecimal("0.30"), 7, new BigDecimal("0.10"), 10_000);

    @ParameterizedTest(name = "[{index}] {0}: {4}일(주말 {5}) = {6}원")
    @CsvSource(delimiter = '|', textBlock = """
            # 설명            | pickup           | return           | daily | days | weekend | total
            평일 1일          | 2026-12-01T10:00 | 2026-12-02T10:00 | 50000 | 1 | 0 |  60000
            1시간도 1일       | 2026-12-01T10:00 | 2026-12-01T11:00 | 50000 | 1 | 0 |  60000
            1분 초과 시 올림  | 2026-12-01T10:00 | 2026-12-02T10:01 | 50000 | 2 | 0 | 120000
            토·일 주말 할증   | 2026-12-05T10:00 | 2026-12-07T10:00 | 50000 | 2 | 2 | 150000
            금~일             | 2026-12-04T10:00 | 2026-12-07T10:00 | 50000 | 3 | 2 | 210000
            6일은 장기할인 없음 | 2026-12-01T10:00 | 2026-12-07T10:00 | 50000 | 6 | 2 | 390000
            7일부터 10% 할인  | 2026-12-01T10:00 | 2026-12-08T10:00 | 50000 | 7 | 2 | 412000
            100원 단위 반올림 | 2026-12-05T10:00 | 2026-12-06T10:00 | 33333 | 1 | 1 |  53300
            """)
    void calculatesTotal(String description, LocalDateTime pickup, LocalDateTime ret, long daily,
                         int days, int weekendDays, long total) {
        PriceBreakdown price = policy.calculate(daily, pickup, ret);

        assertThat(price.rentalDays()).isEqualTo(days);
        assertThat(price.weekendDays()).isEqualTo(weekendDays);
        assertThat(price.total()).isEqualTo(total);
        assertThat(price.total())
                .isEqualTo(price.rentalFee() - price.longTermDiscount() + price.insuranceFee());
    }
}
