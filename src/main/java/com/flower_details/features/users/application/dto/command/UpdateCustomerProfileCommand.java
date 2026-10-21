package com.flower_details.features.users.application.dto.command;

public record UpdateCustomerProfileCommand(
		String names,
		String lastNames,
		String email,
		String phone,
		String documentNumber
) {
}
