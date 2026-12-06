package com.abacus.budget.configuration;

import com.abacus.budget.adapter.out.rest.WorkforceRestAdapter;
import com.abacus.budget.application.port.out.WorkforceClient;
import com.abacus.budget.domain.CostCalculator;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class BudgetConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    CostCalculator costCalculator() {
        return new CostCalculator();
    }

    @Bean
    WorkforceClient workforceClient(RestClient.Builder builder,
            @Value("${abacus.workforce.base-url}") URI baseUri) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        return new WorkforceRestAdapter(builder.requestFactory(requestFactory).build(), baseUri);
    }
}
