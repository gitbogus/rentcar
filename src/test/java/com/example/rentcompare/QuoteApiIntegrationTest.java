package com.example.rentcompare;

import com.example.rentcompare.compare.ComparisonResult;
import com.example.rentcompare.compare.ModelQuote;
import com.example.rentcompare.compare.ProviderStatus;
import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.compare.SortOption;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.Region;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QuoteApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired QuoteComparisonService service;
    @Autowired JdbcTemplate jdbc;

    @Test
    void seededLargeDataset() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vehicle", Integer.class)).isEqualTo(3000);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservation", Integer.class)).isGreaterThan(10_000);
    }

    @Test
    void returnsComparisonFromAllProviders() throws Exception {
        mvc.perform(get("/api/quotes")
                        .param("region", "JEJU")
                        .param("pickupAt", "2026-12-10T10:00")
                        .param("returnAt", "2026-12-13T10:00")
                        .param("carClass", "SUV"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providers", hasSize(5)))
                .andExpect(jsonPath("$.providers[*].status", everyItem(is("SUCCESS"))))
                .andExpect(jsonPath("$.models[*].carClass", everyItem(is("SUV"))))
                .andExpect(jsonPath("$.models[0].offers[0].price.total").isNumber());
    }

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource(delimiter = '|', nullValues = "NULL", textBlock = """
            지역 누락        | NULL   | 2026-12-10T10:00 | 2026-12-13T10:00 | NULL
            없는 지역        | MARS   | 2026-12-10T10:00 | 2026-12-13T10:00 | NULL
            없는 차종        | JEJU   | 2026-12-10T10:00 | 2026-12-13T10:00 | TRUCK
            날짜 형식 오류   | JEJU   | 2026/12/10       | 2026-12-13T10:00 | NULL
            반납이 대여보다 앞 | JEJU | 2026-12-13T10:00 | 2026-12-10T10:00 | NULL
            과거 일시        | JEJU   | 2026-11-30T10:00 | 2026-12-02T10:00 | NULL
            30일 초과        | JEJU   | 2026-12-10T10:00 | 2027-01-20T10:00 | NULL
            """)
    void rejectsInvalidRequests(String caseName, String region, String pickup, String ret, String carClass)
            throws Exception {
        var request = get("/api/quotes").param("pickupAt", pickup).param("returnAt", ret);
        if (region != null) request.param("region", region);
        if (carClass != null) request.param("carClass", carClass);

        mvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").isString());
    }

    /** 모든 지역 x (전체 + 차종별) 조합의 결과를 독립 SQL로 검증 */
    @ParameterizedTest
    @EnumSource(Region.class)
    void resultsMatchDatabaseForEveryRegionAndClass(Region region) {
        LocalDateTime pickup = LocalDateTime.parse("2026-12-05T10:00");
        LocalDateTime ret = LocalDateTime.parse("2026-12-08T09:00");

        DataInvariants.verify(jdbc, service.compare(new QuoteRequest(region, pickup, ret, null), SortOption.PRICE_ASC));
        for (CarClass carClass : CarClass.values()) {
            DataInvariants.verify(jdbc,
                    service.compare(new QuoteRequest(region, pickup, ret, carClass), SortOption.PRICE_ASC));
        }
    }

    @Test
    void sortOptionsOrderModels() {
        QuoteRequest req = new QuoteRequest(Region.SEOUL,
                LocalDateTime.parse("2026-12-10T10:00"), LocalDateTime.parse("2026-12-12T10:00"), null);

        assertThat(service.compare(req, SortOption.PRICE_ASC).models())
                .extracting(ModelQuote::lowestPrice).isSorted();
        assertThat(service.compare(req, SortOption.PRICE_DESC).models())
                .extracting(ModelQuote::lowestPrice).isSortedAccordingTo((a, b) -> Long.compare(b, a));
        assertThat(service.compare(req, SortOption.SAVINGS_DESC).models())
                .extracting(ModelQuote::savings).isSortedAccordingTo((a, b) -> Long.compare(b, a));
    }

    @Test
    void allProvidersRespond() {
        ComparisonResult result = service.compare(new QuoteRequest(Region.BUSAN,
                LocalDateTime.parse("2026-12-10T10:00"), LocalDateTime.parse("2026-12-11T10:00"), null),
                SortOption.PRICE_ASC);
        assertThat(result.providers()).extracting(ProviderStatus::status)
                .containsOnly(ProviderStatus.Status.SUCCESS);
    }

    @Test
    void rendersSearchPage() throws Exception {
        mvc.perform(get("/").param("region", "JEJU")
                        .param("pickupAt", "2026-12-10T10:00").param("returnAt", "2026-12-13T10:00"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("최저가")));
    }
}
