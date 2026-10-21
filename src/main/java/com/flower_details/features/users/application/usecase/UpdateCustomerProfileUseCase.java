package com.flower_details.features.users.application.usecase;

import com.flower_details.features.users.application.dto.command.UpdateCustomerProfileCommand;
import com.flower_details.features.users.application.dto.view.UserProfile;
import com.flower_details.features.users.application.exception.EmailAlreadyRegisteredException;
import com.flower_details.features.users.application.exception.UserNotFoundException;
import com.flower_details.features.users.domain.model.Person;
import com.flower_details.features.users.domain.model.User;
import com.flower_details.features.users.domain.model.UserRole;
import com.flower_details.features.users.domain.repository.PersonRepository;
import com.flower_details.features.users.domain.repository.UserRepository;
import com.flower_details.shared.domain.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdateCustomerProfileUseCase {
	private final UserRepository userRepository;
	private final PersonRepository personRepository;

	@Transactional
	public UserProfile execute(Long userId, UpdateCustomerProfileCommand command) {
		User customer = userRepository.findByIdForUpdate(userId)
				.orElseThrow(() -> new UserNotFoundException(userId));
		if (customer.role() != UserRole.CUSTOMER) {
			throw new DomainException("Solo los clientes pueden editar su perfil");
		}
		if (userRepository.existsByEmailForAnotherUser(command.email().trim(), customer.id())) {
			throw new EmailAlreadyRegisteredException(command.email());
		}
		Person person = personRepository.findByUserId(customer.id())
				.orElseThrow(() -> new UserNotFoundException(customer.id()));
		customer.updateEmail(command.email());
		person.update(command.names(), command.lastNames(), command.phone(), command.documentNumber());
		return UserProfile.from(userRepository.save(customer), personRepository.save(person));
	}
}
