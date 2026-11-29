package com.flower_details.features.order.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.flower_details.features.order.application.dto.view.AssignedOperatorView;
import com.flower_details.features.users.domain.model.UserRole;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AssignedOperatorResponse(
		String name
) {

	public static AssignedOperatorResponse from(AssignedOperatorView operator, UserRole viewerRole) {
		String name = viewerRole.isStaff() ? operator.names() + " " + operator.lastNames() : null;
		return new AssignedOperatorResponse(name);
	}
}
