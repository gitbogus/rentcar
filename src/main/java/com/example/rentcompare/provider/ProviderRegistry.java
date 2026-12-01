package com.example.rentcompare.provider;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 등록된 업체와 요금 정책 조회 */
public class ProviderRegistry {

    private final List<RentalProvider> providers;
    private final Map<String, ProviderProperties> propertiesById;

    public ProviderRegistry(List<RentalProvider> providers, List<ProviderProperties> properties) {
        this.providers = List.copyOf(providers);
        this.propertiesById = properties.stream()
                .collect(Collectors.toUnmodifiableMap(ProviderProperties::id, Function.identity()));
    }

    public List<RentalProvider> providers() { return providers; }

    public Optional<ProviderProperties> properties(String providerId) {
        return Optional.ofNullable(propertiesById.get(providerId));
    }
}
