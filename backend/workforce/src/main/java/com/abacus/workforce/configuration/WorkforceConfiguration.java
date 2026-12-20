package com.abacus.workforce.configuration;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WorkforceConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
