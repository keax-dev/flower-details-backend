package com.flower_details.features.legal.application.service;

import com.flower_details.features.legal.domain.repository.TermsAcceptanceRepository;
import com.flower_details.features.legal.domain.model.TermsAcceptanceContext;
import com.flower_details.shared.domain.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class TermsAcceptanceService {

	public static final String CURRENT_VERSION = "2026-10-22";

	private final TermsAcceptanceRepository repository;
	private final Clock clock;

	public void validate(boolean accepted, String version) {
		if (!accepted) {
			throw new DomainException("Debes aceptar los terminos y condiciones");
		}
		if (!CURRENT_VERSION.equals(version)) {
			throw new DomainException("La version de los terminos ha cambiado. Actualiza la pagina y revisalos nuevamente");
		}
	}

	public void record(Long userId, Long orderId, TermsAcceptanceContext context, String version) {
		repository.save(userId, orderId, context, version, clock.instant());
	}
}
