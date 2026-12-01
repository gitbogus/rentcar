package com.example.rentcompare.provider;

import com.example.rentcompare.domain.QuoteRequest;

import java.time.Duration;
import java.util.List;

/**
 * 로컬 DB(가상 데이터)를 이용하는 업체 구현체.
 * latency 설정으로 외부 API 응답 지연을 흉내낸다.
 */
public class InternalRentalProvider implements RentalProvider {

    private final ProviderProperties props;
    private final PricingPolicy policy;
    private final VehicleSearchRepository repository;
    private final boolean simulateLatency;

    public InternalRentalProvider(ProviderProperties props, VehicleSearchRepository repository,
                                  boolean simulateLatency) {
        this.simulateLatency = simulateLatency;
        this.props = props;
        this.policy = props.pricingPolicy();
        this.repository = repository;
    }

    @Override public String id() { return props.id(); }

    @Override public String name() { return props.name(); }

    @Override
    public List<VehicleOffer> search(QuoteRequest req) {
        simulateLatency();
        return repository.findAvailable(props.id(), req.region(), req.carClass(), req.pickupAt(), req.returnAt())
                .stream()
                .map(v -> new VehicleOffer(props.id(), props.name(), v.id(), v.modelName(), v.carClass(),
                        v.seats(), v.fuelType(), v.branchName(),
                        policy.calculate(v.dailyRate(), req.pickupAt(), req.returnAt())))
                .toList();
    }

    private void simulateLatency() {
        Duration latency = props.latency();
        if (simulateLatency && latency != null && !latency.isZero()) {
            try {
                Thread.sleep(latency);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted", e);
            }
        }
    }
}
