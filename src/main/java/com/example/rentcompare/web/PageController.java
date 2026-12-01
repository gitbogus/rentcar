package com.example.rentcompare.web;

import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.compare.SortOption;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.InvalidRequestException;
import com.example.rentcompare.domain.QuoteRequest;
import com.example.rentcompare.domain.Region;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Controller
public class PageController {

    private final QuoteComparisonService comparisonService;
    private final Clock clock;

    public PageController(QuoteComparisonService comparisonService, Clock clock) {
        this.comparisonService = comparisonService;
        this.clock = clock;
    }

    @GetMapping("/")
    public String index(
            @RequestParam(required = false) Region region,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime pickupAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime returnAt,
            @RequestParam(required = false) CarClass carClass,
            @RequestParam(defaultValue = "PRICE_ASC") SortOption sort,
            Model model) {

        LocalDateTime tomorrow = LocalDateTime.now(clock).truncatedTo(ChronoUnit.DAYS).plusDays(1).withHour(10);
        model.addAttribute("regions", Region.values());
        model.addAttribute("carClasses", CarClass.values());
        model.addAttribute("sorts", SortOption.values());
        model.addAttribute("region", region == null ? Region.JEJU : region);
        model.addAttribute("pickupAt", pickupAt == null ? tomorrow : pickupAt);
        model.addAttribute("returnAt", returnAt == null ? tomorrow.plusDays(3) : returnAt);
        model.addAttribute("carClass", carClass);
        model.addAttribute("sort", sort);

        if (region != null) {
            try {
                model.addAttribute("result",
                        comparisonService.compare(new QuoteRequest(region, pickupAt, returnAt, carClass), sort));
            } catch (InvalidRequestException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        return "index";
    }
}
