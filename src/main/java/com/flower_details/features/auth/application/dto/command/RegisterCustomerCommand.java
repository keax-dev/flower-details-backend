package com.flower_details.features.auth.application.dto.command;

public record RegisterCustomerCommand(
		String names,
		String lastNames,
		String email,
		String password,
		String phone,
		String documentNumber,
		boolean termsAccepted,
		String termsVersion
) {
}
