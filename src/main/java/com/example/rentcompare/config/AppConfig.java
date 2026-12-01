package com.example.rentcompare.config;

import com.example.rentcompare.compare.QuoteComparisonService;
import com.example.rentcompare.domain.RentalPeriodValidator;
import com.example.rentcompare.provider.InternalRentalProvider;
import com.example.rentcompare.provider.ProviderRegistry;
import com.example.rentcompare.provider.RentalProvider;
import com.example.rentcompare.provider.VehicleSearchRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class AppConfig {

    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Bean
    Clock clock(AppProperties props) {
        if (props.fixedNow() != null) {
            return Clock.fixed(props.fixedNow().atZone(ZONE).toInstant(), ZONE);
        }
        return Clock.system(ZONE);
    }

    @Bean
    RentalPeriodValidator rentalPeriodValidator(Clock clock) {
        return new RentalPeriodValidator(clock);
    }

    @Bean
    ProviderRegistry providerRegistry(AppProperties props, VehicleSearchRepository repository) {
        List<RentalProvider> providers = props.providers().stream()
                .<RentalProvider>map(p -> new InternalRentalProvider(p, repository, props.compare().simulateLatency()))
                .toList();
        return new ProviderRegistry(providers, props.providers());
    }

    /** 업체 호출은 I/O 대기 위주라 가상 스레드 사용 */
    @Bean(destroyMethod = "close")
    ExecutorService providerExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean
    QuoteComparisonService quoteComparisonService(ProviderRegistry registry, ExecutorService providerExecutor,
                                                  AppProperties props, RentalPeriodValidator validator) {
        return new QuoteComparisonService(registry.providers(), providerExecutor,
                props.compare().providerTimeout(), validator);
    }
}
