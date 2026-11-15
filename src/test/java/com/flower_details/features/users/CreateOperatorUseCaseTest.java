package com.flower_details.features.users;

import com.flower_details.features.users.application.dto.command.CreateOperatorCommand;
import com.flower_details.features.users.application.dto.command.CreateStaffCommand;
import com.flower_details.features.users.application.dto.view.UserProfile;
import com.flower_details.features.users.application.usecase.CreateOperatorUseCase;
import com.flower_details.features.users.application.usecase.CreateStaffUseCase;
import com.flower_details.features.users.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CreateOperatorUseCaseTest {

	@Test
	void delegatesOperatorCreationToTheStaffUseCase() {
		CreateStaffUseCase staffUseCase = mock(CreateStaffUseCase.class);
		CreateOperatorUseCase useCase = new CreateOperatorUseCase(staffUseCase);
		CreateOperatorCommand command = new CreateOperatorCommand(
				"Ana", "Paz", "ana@example.com", "password", "0999999999", false
		);
		CreateStaffCommand staffCommand = new CreateStaffCommand(
				"Ana", "Paz", "ana@example.com", "password", "0999999999", UserRole.OPERATOR, false
		);
		UserProfile expected = mock(UserProfile.class);
		when(staffUseCase.execute(staffCommand)).thenReturn(expected);

		assertSame(expected, useCase.execute(command));
		verify(staffUseCase).execute(staffCommand);
	}
}
