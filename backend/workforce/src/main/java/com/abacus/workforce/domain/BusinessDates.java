package com.abacus.workforce.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

public final class BusinessDates {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Madrid");

    private BusinessDates() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(BUSINESS_ZONE));
    }
}
