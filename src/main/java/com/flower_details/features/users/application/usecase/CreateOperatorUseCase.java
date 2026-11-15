package com.flower_details.features.users.application.usecase;

import com.flower_details.features.users.application.dto.command.CreateOperatorCommand;
import com.flower_details.features.users.application.dto.command.CreateStaffCommand;
import com.flower_details.features.users.application.dto.view.UserProfile;
import com.flower_details.features.users.domain.model.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CreateOperatorUseCase {

	private final CreateStaffUseCase createStaffUseCase;

	public UserProfile execute(CreateOperatorCommand command) {
		return createStaffUseCase.execute(new CreateStaffCommand(
				command.names(), command.lastNames(), command.email(), command.password(),
				command.phone(), UserRole.OPERATOR, command.active()
		));
	}
}
