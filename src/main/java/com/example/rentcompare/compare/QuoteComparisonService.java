package com.example.rentcompare.compare;

import com.example.rentcompare.compare.ProviderStatus.Status;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.RentalPeriodValidator;
import com.example.rentcompare.provider.RentalProvider;
import com.example.rentcompare.provider.VehicleOffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * 모든 업체에 병렬로 견적을 요청하고, 차량 모델 기준으로 묶어 비교한다.
 * 일부 업체가 실패하거나 응답이 늦어도 나머지 결과는 반환한다.
 */
public class QuoteComparisonService {

    private static final Logger log = LoggerFactory.getLogger(QuoteComparisonService.class);

    private final List<RentalProvider> providers;
    private final Executor executor;
    private final Duration providerTimeout;
    private final RentalPeriodValidator validator;

    public QuoteComparisonService(List<RentalProvider> providers, Executor executor,
                                  Duration providerTimeout, RentalPeriodValidator validator) {
        this.providers = List.copyOf(providers);
        this.executor = executor;
        this.providerTimeout = providerTimeout;
        this.validator = validator;
    }

    public ComparisonResult compare(QuoteRequest request, SortOption sort) {
        validator.validate(request);

        List<CompletableFuture<ProviderResponse>> futures = providers.stream()
                .map(p -> callProvider(p, request))
                .toList();

        List<ProviderStatus> statuses = new ArrayList<>();
        List<VehicleOffer> allOffers = new ArrayList<>();
        for (CompletableFuture<ProviderResponse> f : futures) {
            ProviderResponse r = f.join();
            statuses.add(r.status());
            allOffers.addAll(r.offers());
        }

        List<ModelQuote> models = groupByModel(allOffers);
        models.sort(comparator(sort == null ? SortOption.PRICE_ASC : sort));
        return new ComparisonResult(request, models, statuses);
    }

    private CompletableFuture<ProviderResponse> callProvider(RentalProvider provider, QuoteRequest request) {
        long start = System.nanoTime();
        return CompletableFuture
                .supplyAsync(() -> provider.search(request), executor)
                .orTimeout(providerTimeout.toMillis(), TimeUnit.MILLISECONDS)
                .handle((offers, error) -> {
                    long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                    if (error == null) {
                        return new ProviderResponse(offers, new ProviderStatus(
                                provider.id(), provider.name(), Status.SUCCESS, offers.size(), elapsed, null));
                    }
                    Throwable cause = error instanceof CompletionException && error.getCause() != null
                            ? error.getCause() : error;
                    if (cause instanceof TimeoutException) {
                        log.warn("provider {} timed out after {}ms", provider.id(), elapsed);
                        return new ProviderResponse(List.of(), new ProviderStatus(
                                provider.id(), provider.name(), Status.TIMEOUT, 0, elapsed, "응답 시간 초과"));
                    }
                    log.warn("provider {} failed: {}", provider.id(), cause.toString());
                    return new ProviderResponse(List.of(), new ProviderStatus(
                            provider.id(), provider.name(), Status.FAILED, 0, elapsed, "업체 조회 실패"));
                });
    }

    /** 모델명 기준으로 묶고, 업체별로 최저가 차량 1대 + 예약 가능 대수를 대표 견적으로 만든다 */
    static List<ModelQuote> groupByModel(List<VehicleOffer> offers) {
        Map<String, List<VehicleOffer>> byModel = offers.stream()
                .collect(Collectors.groupingBy(VehicleOffer::modelName, LinkedHashMap::new, Collectors.toList()));

        List<ModelQuote> result = new ArrayList<>();
        for (List<VehicleOffer> modelOffers : byModel.values()) {
            Map<String, List<VehicleOffer>> byProvider = modelOffers.stream()
                    .collect(Collectors.groupingBy(VehicleOffer::providerId));

            List<ProviderOffer> providerOffers = byProvider.values().stream()
                    .map(list -> {
                        VehicleOffer cheapest = list.stream()
                                .min(Comparator.comparingLong((VehicleOffer o) -> o.price().total())
                                        .thenComparingLong(VehicleOffer::vehicleId))
                                .orElseThrow();
                        return new ProviderOffer(cheapest.providerId(), cheapest.providerName(),
                                cheapest.vehicleId(), cheapest.branchName(), list.size(), cheapest.price());
                    })
                    .sorted(Comparator.comparingLong((ProviderOffer o) -> o.price().total())
                            .thenComparing(ProviderOffer::providerId))
                    .toList();

            VehicleOffer sample = modelOffers.getFirst();
            result.add(new ModelQuote(sample.modelName(), sample.carClass(), sample.seats(), sample.fuelType(),
                    providerOffers.getFirst().price().total(),
                    providerOffers.getLast().price().total(),
                    providerOffers));
        }
        return result;
    }

    private static Comparator<ModelQuote> comparator(SortOption sort) {
        Comparator<ModelQuote> byName = Comparator.comparing(ModelQuote::modelName);
        return switch (sort) {
            case PRICE_ASC -> Comparator.comparingLong(ModelQuote::lowestPrice).thenComparing(byName);
            case PRICE_DESC -> Comparator.comparingLong(ModelQuote::lowestPrice).reversed().thenComparing(byName);
            case SAVINGS_DESC -> Comparator.comparingLong(ModelQuote::savings).reversed().thenComparing(byName);
        };
    }

    private record ProviderResponse(List<VehicleOffer> offers, ProviderStatus status) {
    }
}
