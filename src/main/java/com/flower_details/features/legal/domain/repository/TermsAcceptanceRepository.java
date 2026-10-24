package com.flower_details.features.legal.domain.repository;

import com.flower_details.features.legal.domain.model.TermsAcceptanceContext;
import java.time.Instant;

public interface TermsAcceptanceRepository {
	void save(Long userId, Long orderId, TermsAcceptanceContext context, String termsVersion, Instant acceptedAt);
}
