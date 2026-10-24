package com.flower_details.features.legal.infrastructure.persistence;

import com.flower_details.features.legal.domain.model.TermsAcceptanceContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "terms_acceptances")
class TermsAcceptanceJpaEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "order_id", updatable = false)
	private Long orderId;

	@Column(nullable = false, length = 20, updatable = false)
	@Enumerated(EnumType.STRING)
	private TermsAcceptanceContext context;

	@Column(name = "terms_version", nullable = false, length = 30, updatable = false)
	private String termsVersion;

	@Column(name = "accepted_at", nullable = false, updatable = false)
	private Instant acceptedAt;

	TermsAcceptanceJpaEntity(Long userId, Long orderId, TermsAcceptanceContext context, String termsVersion, Instant acceptedAt) {
		this.userId = userId;
		this.orderId = orderId;
		this.context = context;
		this.termsVersion = termsVersion;
		this.acceptedAt = acceptedAt;
	}
}
