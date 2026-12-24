package com.trackflow.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    /**
     * Rate sheets run from calendar date to calendar date, so the app needs to know which day it is.
     * The time zone is the business's own, for example Asia/Kolkata. The default is UTC.
     */
    @Bean
    Clock clock(@Value("${app.timezone:UTC}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
