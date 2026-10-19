package com.flower_details.features.dashboard;

import com.flower_details.features.dashboard.application.usecase.RetrieveDashboardOverviewUseCase;
import com.flower_details.features.dashboard.domain.model.DashboardOverview;
import com.flower_details.features.dashboard.domain.repository.DashboardRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RetrieveDashboardOverviewUseCaseTest {

	private final DashboardRepository repository = mock(DashboardRepository.class);
	private final ZoneId businessZoneId = ZoneId.of("America/Guayaquil");
	private final Clock clock = Clock.fixed(Instant.parse("2026-10-20T02:00:00Z"), ZoneOffset.UTC);
	private final RetrieveDashboardOverviewUseCase useCase = new RetrieveDashboardOverviewUseCase(repository, clock, businessZoneId);

	@Test
	void usesBusinessDateForDefaultPeriod() {
		when(repository.overview(any(), any())).thenReturn(emptyOverview());

		useCase.execute(null, null);

		verify(repository).overview(Instant.parse("2026-10-19T05:00:00Z"), Instant.parse("2026-10-20T05:00:00Z"));
	}

	@Test
	void convertsSelectedCalendarDatesToBusinessDayBoundaries() {
		when(repository.overview(any(), any())).thenReturn(emptyOverview());

		useCase.execute(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 19));

		verify(repository).overview(Instant.parse("2026-10-01T05:00:00Z"), Instant.parse("2026-10-20T05:00:00Z"));
	}

	private static DashboardOverview emptyOverview() {
		return new DashboardOverview(0, BigDecimal.ZERO, 0, 0, List.of(), List.of());
	}
}
