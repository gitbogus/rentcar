package com.example.rentcompare.web;

import com.example.rentcompare.compare.ComparisonResult;
import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.compare.SortOption;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.Region;
import com.example.rentcompare.provider.ProviderRegistry;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class QuoteApiController {

    private final QuoteComparisonService comparisonService;
    private final ProviderRegistry registry;

    public QuoteApiController(QuoteComparisonService comparisonService, ProviderRegistry registry) {
        this.comparisonService = comparisonService;
        this.registry = registry;
    }

    /** 예: GET /api/quotes?region=JEJU&pickupAt=2026-12-10T10:00&returnAt=2026-12-13T10:00&carClass=SUV */
    @GetMapping("/quotes")
    public ComparisonResult quotes(
            @RequestParam Region region,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime pickupAt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime returnAt,
            @RequestParam(required = false) CarClass carClass,
            @RequestParam(defaultValue = "PRICE_ASC") SortOption sort) {
        return comparisonService.compare(new QuoteRequest(region, pickupAt, returnAt, carClass), sort);
    }

    @GetMapping("/providers")
    public List<Map<String, String>> providers() {
        return registry.providers().stream()
                .map(p -> Map.of("id", p.id(), "name", p.name()))
                .toList();
    }
}
