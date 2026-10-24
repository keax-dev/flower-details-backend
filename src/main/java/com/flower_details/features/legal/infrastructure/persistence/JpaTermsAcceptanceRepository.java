package com.flower_details.features.legal.infrastructure.persistence;

import com.flower_details.features.legal.domain.repository.TermsAcceptanceRepository;
import com.flower_details.features.legal.domain.model.TermsAcceptanceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
@RequiredArgsConstructor
class JpaTermsAcceptanceRepository implements TermsAcceptanceRepository {
	private final SpringDataTermsAcceptanceJpaRepository repository;

	@Override
	public void save(Long userId, Long orderId, TermsAcceptanceContext context, String termsVersion, Instant acceptedAt) {
		repository.save(new TermsAcceptanceJpaEntity(userId, orderId, context, termsVersion, acceptedAt));
	}
}
