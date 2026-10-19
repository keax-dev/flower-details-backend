package com.flower_details.features.dashboard.application.usecase;

import com.flower_details.features.dashboard.application.dto.view.DashboardOverviewView;
import com.flower_details.features.dashboard.domain.repository.DashboardRepository;
import com.flower_details.shared.domain.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class RetrieveDashboardOverviewUseCase {

    private final DashboardRepository dashboardRepository;
    private final Clock clock;
    private final ZoneId businessZoneId;

    @Transactional(readOnly = true)
    public DashboardOverviewView execute(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock.withZone(businessZoneId));
        LocalDate rangeStart = from == null ? today : from;
        LocalDate rangeEnd = to == null ? today : to;
        if (rangeStart.isAfter(rangeEnd)) {
            throw new DomainException("La fecha inicial no puede ser posterior a la fecha final");
        }
        Instant periodStart = rangeStart.atStartOfDay(businessZoneId).toInstant();
        Instant nextPeriodStart = rangeEnd.plusDays(1).atStartOfDay(businessZoneId).toInstant();
        return DashboardOverviewView.from(dashboardRepository.overview(periodStart, nextPeriodStart));
    }
}
