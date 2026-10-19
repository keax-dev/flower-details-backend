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
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CustomerAdministrationIntegrationTests {

	@Autowired private MockMvc mockMvc;
	@Autowired private UserRepository userRepository;
	@Autowired private PersonRepository personRepository;
	@Autowired private BCryptPasswordService passwordService;

	@Test
	void onlyAdministratorsCanListCustomerAccounts() throws Exception {
		String suffix = UUID.randomUUID().toString();
		String password = "Password123";
		User admin = createUser("admin-" + suffix + "@flowerdetails.test", password, UserRole.ADMIN);
		User customer = createUser("customer-" + suffix + "@flowerdetails.test", password, UserRole.CUSTOMER);

		mockMvc.perform(get("/api/users/customers").cookie(login(admin.email(), password)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items").isNotEmpty())
				.andExpect(jsonPath("$.items[*].role").value(everyItem(is("CUSTOMER"))));
		mockMvc.perform(get("/api/users/customers").cookie(login(customer.email(), password)))
				.andExpect(status().isForbidden());
	}

	@Test
	void administratorCanDeactivateReactivateAndDeleteCustomer() throws Exception {
		String suffix = UUID.randomUUID().toString();
		String password = "Password123";
		User admin = createUser("admin-" + suffix + "@flowerdetails.test", password, UserRole.ADMIN);
		User customer = createUser("customer-" + suffix + "@flowerdetails.test", password, UserRole.CUSTOMER);
		Cookie adminCookie = login(admin.email(), password);
		CsrfTestToken csrfToken = CsrfTestToken.obtain(mockMvc);

		mockMvc.perform(patch("/api/users/{id}/deactivate", customer.id())
					.cookie(adminCookie, csrfToken.cookie())
					.header(csrfToken.headerName(), csrfToken.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(false));
		mockMvc.perform(patch("/api/users/{id}/activate", customer.id())
					.cookie(adminCookie, csrfToken.cookie())
					.header(csrfToken.headerName(), csrfToken.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(true));
		mockMvc.perform(delete("/api/users/{id}", customer.id())
					.cookie(adminCookie, csrfToken.cookie())
					.header(csrfToken.headerName(), csrfToken.token()))
				.andExpect(status().isNoContent());
		assertThat(userRepository.findById(customer.id())).isEmpty();
	}

	private User createUser(String email, String password, UserRole role) {
		User user = userRepository.save(role == UserRole.CUSTOMER
				? User.registerCustomer(email, passwordService.hash(password))
				: User.createStaff(email, passwordService.hash(password), role));
		personRepository.save(Person.create(user.id(), "Usuario", "De prueba", "0999999999", null));
		return user;
	}

	private Cookie login(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
				.andExpect(status().isOk())
				.andReturn();
		Cookie cookie = result.getResponse().getCookie("flower_details_test_access_token");
		assertThat(cookie).isNotNull();
		return cookie;
	}
}
