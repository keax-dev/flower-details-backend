package com.flower_details.features.dashboard.presentation.controller;

import com.flower_details.features.dashboard.application.usecase.RetrieveDashboardOverviewUseCase;
import com.flower_details.features.dashboard.presentation.dto.response.DashboardOverviewResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
class DashboardController {

    private final RetrieveDashboardOverviewUseCase retrieveDashboardOverviewUseCase;

    @GetMapping("/overview")
    @PreAuthorize("hasRole('ADMIN')")
    DashboardOverviewResponse overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return DashboardOverviewResponse.from(retrieveDashboardOverviewUseCase.execute(from, to));
    }
}
