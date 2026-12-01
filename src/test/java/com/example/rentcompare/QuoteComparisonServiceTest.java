package com.example.rentcompare;

import com.example.rentcompare.compare.ComparisonResult;
import com.example.rentcompare.compare.ModelQuote;
import com.example.rentcompare.compare.ProviderStatus;
import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.compare.SortOption;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.Region;
import com.example.rentcompare.domain.RentalPeriodValidator;
import com.example.rentcompare.provider.PriceBreakdown;
import com.example.rentcompare.provider.RentalProvider;
import com.example.rentcompare.provider.VehicleOffer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class QuoteComparisonServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final Clock CLOCK =
            Clock.fixed(LocalDateTime.parse("2026-12-01T09:00").atZone(ZONE).toInstant(), ZONE);
    private static final QuoteRequest REQUEST = new QuoteRequest(Region.JEJU,
            LocalDateTime.parse("2026-12-02T10:00"), LocalDateTime.parse("2026-12-04T10:00"), null);

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void tearDown() { executor.close(); }

    private QuoteComparisonService service(RentalProvider... providers) {
        return new QuoteComparisonService(List.of(providers), executor, Duration.ofMillis(300),
                new RentalPeriodValidator(CLOCK));
    }

    @Test
    void groupsByModelAndPicksCheapestVehiclePerProvider() {
        RentalProvider a = provider("a", req -> List.of(
                offer("a", 1, "아반떼", 100_000), offer("a", 2, "아반떼", 90_000), offer("a", 3, "카니발", 200_000)));
        RentalProvider b = provider("b", req -> List.of(
                offer("b", 10, "아반떼", 95_000), offer("b", 11, "카니발", 150_000)));

        ComparisonResult result = service(a, b).compare(REQUEST, SortOption.PRICE_ASC);

        assertThat(result.models()).extracting(ModelQuote::modelName).containsExactly("아반떼", "카니발");
        ModelQuote avante = result.models().getFirst();
        assertThat(avante.lowestPrice()).isEqualTo(90_000);
        assertThat(avante.highestPrice()).isEqualTo(95_000);
        assertThat(avante.offers().getFirst().vehicleId()).isEqualTo(2);
        assertThat(avante.offers().getFirst().availableCount()).isEqualTo(2);
        assertThat(result.totalAvailableVehicles()).isEqualTo(5);
    }

    @Test
    void sortsBySavings() {
        RentalProvider a = provider("a", req -> List.of(offer("a", 1, "아반떼", 100_000), offer("a", 2, "카니발", 200_000)));
        RentalProvider b = provider("b", req -> List.of(offer("b", 3, "아반떼", 99_000), offer("b", 4, "카니발", 150_000)));

        ComparisonResult result = service(a, b).compare(REQUEST, SortOption.SAVINGS_DESC);

        assertThat(result.models()).extracting(ModelQuote::modelName).containsExactly("카니발", "아반떼");
    }

    @Test
    void returnsPartialResultWhenProvidersFailOrTimeOut() {
        RentalProvider ok = provider("ok", req -> List.of(offer("ok", 1, "모닝", 50_000)));
        RentalProvider broken = provider("broken", req -> { throw new IllegalStateException("API 500"); });
        RentalProvider slow = provider("slow", req -> {
            sleep(2_000);
            return List.of(offer("slow", 2, "모닝", 10_000));
        });

        long start = System.currentTimeMillis();
        ComparisonResult result = service(ok, broken, slow).compare(REQUEST, SortOption.PRICE_ASC);
        long elapsed = System.currentTimeMillis() - start;

        assertThat(elapsed).as("느린 업체를 기다리지 않아야 함").isLessThan(1_500);
        assertThat(result.providers())
                .extracting(ProviderStatus::providerId, ProviderStatus::status)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("ok", ProviderStatus.Status.SUCCESS),
                        org.assertj.core.groups.Tuple.tuple("broken", ProviderStatus.Status.FAILED),
                        org.assertj.core.groups.Tuple.tuple("slow", ProviderStatus.Status.TIMEOUT));
        assertThat(result.models()).hasSize(1);
        assertThat(result.models().getFirst().lowestPrice()).isEqualTo(50_000);
    }

    private static RentalProvider provider(String id, Function<QuoteRequest, List<VehicleOffer>> fn) {
        return new RentalProvider() {
            @Override public String id() { return id; }
            @Override public String name() { return id.toUpperCase(); }
            @Override public List<VehicleOffer> search(QuoteRequest request) { return fn.apply(request); }
        };
    }

    private static VehicleOffer offer(String providerId, long vehicleId, String model, long total) {
        return new VehicleOffer(providerId, providerId.toUpperCase(), vehicleId, model, CarClass.SMALL, 5, "가솔린",
                "제주공항점", new PriceBreakdown(2, 0, total, 0, 0, total));
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
