package com.example.rentcompare;

import com.example.rentcompare.compare.ComparisonResult;
import com.example.rentcompare.compare.ProviderOffer;
import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.compare.SortOption;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.Region;
import com.example.rentcompare.reservation.ReservationConflictException;
import com.example.rentcompare.reservation.ReservationRequest;
import com.example.rentcompare.reservation.ReservationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 시드 예약이 없는 먼 미래 기간을 사용해 다른 테스트와 간섭하지 않게 한다 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReservationIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired QuoteComparisonService comparisonService;
    @Autowired ReservationService reservationService;

    @Test
    void reserveThenConflictThenCancel() throws Exception {
        LocalDateTime pickup = LocalDateTime.parse("2027-05-01T10:00");
        LocalDateTime ret = LocalDateTime.parse("2027-05-04T10:00");
        QuoteRequest quote = new QuoteRequest(Region.JEJU, pickup, ret, CarClass.SUV);

        ComparisonResult before = comparisonService.compare(quote, SortOption.PRICE_ASC);
        ProviderOffer best = before.models().getFirst().offers().getFirst();
        String body = json(new ReservationRequest(best.vehicleId(), "홍길동", pickup, ret));

        String created = mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(best.price().total()))
                .andReturn().getResponse().getContentAsString();
        long reservationId = objectMapper.readTree(created).get("id").asLong();

        // 같은 차량, 겹치는 기간 → 409
        String overlapping = json(new ReservationRequest(best.vehicleId(), "임꺽정",
                pickup.plusDays(2), ret.plusDays(2)));
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(overlapping))
                .andExpect(status().isConflict());

        // 반납 시각에 바로 이어지는 예약은 허용
        String adjacent = json(new ReservationRequest(best.vehicleId(), "장길산", ret, ret.plusDays(1)));
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(adjacent))
                .andExpect(status().isCreated());

        // 예약된 차량은 견적에서 빠진다
        ComparisonResult after = comparisonService.compare(quote, SortOption.PRICE_ASC);
        assertThat(after.totalAvailableVehicles()).isEqualTo(before.totalAvailableVehicles() - 1);

        mvc.perform(delete("/api/reservations/{id}", reservationId)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/reservations/{id}", reservationId)).andExpect(status().isNotFound());

        assertThat(comparisonService.compare(quote, SortOption.PRICE_ASC).totalAvailableVehicles())
                .isEqualTo(before.totalAvailableVehicles());
    }

    @Test
    void rejectsUnknownVehicleAndInvalidBody() throws Exception {
        String unknown = json(new ReservationRequest(999_999L, "홍길동",
                LocalDateTime.parse("2027-05-01T10:00"), LocalDateTime.parse("2027-05-02T10:00")));
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(unknown))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void concurrentReservationsForSameVehicleOnlyOneSucceeds() throws Exception {
        LocalDateTime pickup = LocalDateTime.parse("2027-05-10T10:00");
        LocalDateTime ret = LocalDateTime.parse("2027-05-12T10:00");
        long vehicleId = comparisonService.compare(new QuoteRequest(Region.SEOUL, pickup, ret, null), SortOption.PRICE_ASC)
                .models().getFirst().offers().getFirst().vehicleId();

        int threads = 30;
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            int n = i;
            // 기간을 조금씩 다르게 해도 모두 겹친다
            tasks.add(() -> {
                try {
                    reservationService.reserve(new ReservationRequest(vehicleId, "고객" + n,
                            pickup.plusHours(n % 5), ret.plusHours(n % 5)));
                    return true;
                } catch (ReservationConflictException e) {
                    return false;
                }
            });
        }

        int success = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (Future<Boolean> f : pool.invokeAll(tasks)) {
                if (f.get()) success++;
            }
        }
        assertThat(success).isEqualTo(1);
    }

    private String json(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }
}
