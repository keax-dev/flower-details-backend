package com.flower_details.shared.infrastructure.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
class TimeConfiguration {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	ZoneId businessZoneId(@Value("${app.business-zone-id:America/Guayaquil}") String zoneId) {
		return ZoneId.of(zoneId);
	}
}
