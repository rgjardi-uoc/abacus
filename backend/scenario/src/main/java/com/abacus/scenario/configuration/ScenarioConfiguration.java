package com.abacus.scenario.configuration;

import com.abacus.scenario.adapter.out.rest.BudgetRestAdapter;
import com.abacus.scenario.adapter.out.rest.WorkforceRestAdapter;
import com.abacus.scenario.application.port.out.BudgetClient;
import com.abacus.scenario.application.port.out.WorkforceClient;
import com.abacus.scenario.domain.ScenarioCalculator;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class ScenarioConfiguration {
    @Bean
    Clock clock() { return Clock.systemUTC(); }

    @Bean
    ScenarioCalculator scenarioCalculator() { return new ScenarioCalculator(); }

    @Bean
    BudgetClient budgetClient(RestClient.Builder builder, @Value("${abacus.budget.base-url}") URI baseUri) {
        return new BudgetRestAdapter(restClient(builder), baseUri);
    }

    @Bean
    WorkforceClient workforceClient(RestClient.Builder builder, @Value("${abacus.workforce.base-url}") URI baseUri) {
        return new WorkforceRestAdapter(restClient(builder), baseUri);
    }

    private RestClient restClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        return builder.requestFactory(factory).build();
    }
}
