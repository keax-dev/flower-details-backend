package com.flower_details.features.dashboard.domain.repository;

import com.flower_details.features.dashboard.domain.model.DashboardOverview;

import java.time.Instant;

public interface DashboardRepository {
    DashboardOverview overview(Instant dayStart, Instant nextDayStart);
}
