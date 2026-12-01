package com.example.rentcompare;

import com.example.rentcompare.domain.InvalidRequestException;
import com.example.rentcompare.domain.RentalPeriodValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RentalPeriodValidatorTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private final RentalPeriodValidator validator = new RentalPeriodValidator(
            Clock.fixed(LocalDateTime.parse("2026-12-01T09:00").atZone(ZONE).toInstant(), ZONE));

    @ParameterizedTest(name = "{0} ~ {1}: {2}")
    @CsvSource(delimiter = '|', textBlock = """
            2026-12-02T10:00 | 2026-12-02T10:00 | 반납 일시는 대여 일시 이후
            2026-12-03T10:00 | 2026-12-02T10:00 | 반납 일시는 대여 일시 이후
            2026-12-01T08:59 | 2026-12-02T10:00 | 과거 일시
            2026-12-02T10:00 | 2027-01-01T10:01 | 최대 30일
            2027-06-01T10:00 | 2027-06-02T10:00 | 최대 180일
            """)
    void rejectsInvalidPeriod(LocalDateTime pickup, LocalDateTime ret, String message) {
        assertThatThrownBy(() -> validator.validate(pickup, ret))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining(message);
    }

    @Test
    void acceptsBoundaryValues() {
        assertThatCode(() -> validator.validate(
                LocalDateTime.parse("2026-12-01T09:00"), LocalDateTime.parse("2026-12-31T09:00")))
                .doesNotThrowAnyException();
    }
}
