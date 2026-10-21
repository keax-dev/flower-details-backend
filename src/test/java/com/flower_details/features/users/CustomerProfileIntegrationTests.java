package com.flower_details.features.users;

import com.flower_details.features.users.domain.model.Person;
import com.flower_details.features.users.domain.model.User;
import com.flower_details.features.users.domain.model.UserRole;
import com.flower_details.features.users.domain.repository.PersonRepository;
import com.flower_details.features.users.domain.repository.UserRepository;
import com.flower_details.shared.infrastructure.security.BCryptPasswordService;
import com.flower_details.support.CsrfTestToken;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CustomerProfileIntegrationTests {
	@Autowired private MockMvc mockMvc;
	@Autowired private UserRepository userRepository;
	@Autowired private PersonRepository personRepository;
	@Autowired private BCryptPasswordService passwordService;

	@Test
	void customerUpdatesOnlyTheirOwnProfileAndKeepsTheirRoleAndPassword() throws Exception {
		String suffix = UUID.randomUUID().toString();
		User customer = createUser("customer-" + suffix + "@flowerdetails.test", UserRole.CUSTOMER);
		User other = createUser("other-" + suffix + "@flowerdetails.test", UserRole.CUSTOMER);
		String originalPasswordHash = customer.passwordHash();
		CsrfTestToken csrf = CsrfTestToken.obtain(mockMvc);
		String updatedEmail = "new-" + suffix + "@flowerdetails.test";
		String documentNumber = "DOC-" + suffix.substring(0, 20);

		mockMvc.perform(put("/api/me")
				.cookie(login(customer.email()), csrf.cookie())
				.header(csrf.headerName(), csrf.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(profile("  Ana  ", "  Flores  ", updatedEmail.toUpperCase(), "0991234567", documentNumber)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(customer.id()))
				.andExpect(jsonPath("$.names").value("Ana"))
				.andExpect(jsonPath("$.email").value(updatedEmail))
				.andExpect(jsonPath("$.role").value("CUSTOMER"));

		User updated = userRepository.findById(customer.id()).orElseThrow();
		Person person = personRepository.findByUserId(customer.id()).orElseThrow();
		assertThat(updated.passwordHash()).isEqualTo(originalPasswordHash);
		assertThat(updated.role()).isEqualTo(UserRole.CUSTOMER);
		assertThat(person.names()).isEqualTo("Ana");
		assertThat(person.documentNumber()).isEqualTo(documentNumber);
		assertThat(userRepository.findById(other.id()).orElseThrow().email()).isEqualTo(other.email());
	}

	@Test
	void rejectsDuplicateEmailAndStaffUpdates() throws Exception {
		String suffix = UUID.randomUUID().toString();
		User customer = createUser("customer-" + suffix + "@flowerdetails.test", UserRole.CUSTOMER);
		User other = createUser("other-" + suffix + "@flowerdetails.test", UserRole.CUSTOMER);
		User admin = createUser("admin-" + suffix + "@flowerdetails.test", UserRole.ADMIN);
		CsrfTestToken csrf = CsrfTestToken.obtain(mockMvc);
		String request = profile("Ana", "Flores", other.email(), "", "");

		mockMvc.perform(put("/api/me")
				.cookie(login(customer.email()), csrf.cookie())
				.header(csrf.headerName(), csrf.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isConflict());
		assertThat(userRepository.findById(customer.id()).orElseThrow().email()).isEqualTo(customer.email());

		mockMvc.perform(put("/api/me")
				.cookie(login(admin.email()), csrf.cookie())
				.header(csrf.headerName(), csrf.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isForbidden());
	}

	private User createUser(String email, UserRole role) {
		User user = userRepository.save(role == UserRole.CUSTOMER
				? User.registerCustomer(email, passwordService.hash("Password123"))
				: User.createStaff(email, passwordService.hash("Password123"), role));
		personRepository.save(Person.create(user.id(), "Usuario", "De prueba", null, null));
		return user;
	}

	private Cookie login(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"%s\",\"password\":\"Password123\"}".formatted(email)))
				.andExpect(status().isOk())
				.andReturn();
		Cookie cookie = result.getResponse().getCookie("flower_details_test_access_token");
		assertThat(cookie).isNotNull();
		return cookie;
	}

	private String profile(String names, String lastNames, String email, String phone, String documentNumber) {
		return """
				{"names":"%s","lastNames":"%s","email":"%s","phone":"%s","documentNumber":"%s"}
				""".formatted(names, lastNames, email, phone, documentNumber);
	}
}
