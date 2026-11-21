package com.flower_details.features.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthCookieIntegrationTests {

	private static final String ACCESS_COOKIE_NAME = "flower_details_test_access_token";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void authenticatedRequestsPreserveCsrfCookieAcrossConsecutiveMutations() throws Exception {
		String email = "csrf-stability-" + UUID.randomUUID() + "@flowerdetails.test";
		var registered = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
				.content("""
				{"names":"Cliente","lastNames":"Demo","email":"%s","password":"Password123","termsAccepted":true,"termsVersion":"2026-10-22"}
				""".formatted(email))).andExpect(status().isCreated()).andReturn();
		Cookie access = registered.getResponse().getCookie(ACCESS_COOKIE_NAME);
		var csrf = com.flower_details.support.CsrfTestToken.obtain(mockMvc);
		var restored = mockMvc.perform(get("/api/me").cookie(access, csrf.cookie()))
				.andExpect(status().isOk()).andReturn();
		assertThat(restored.getResponse().getCookie("XSRF-TOKEN")).isNull();
		for (int attempt = 0; attempt < 3; attempt++) {
			var updated = mockMvc.perform(put("/api/me").cookie(access, csrf.cookie())
					.header(csrf.headerName(), csrf.token()).contentType(MediaType.APPLICATION_JSON)
					.content("""
					{"names":"Cliente","lastNames":"Demo","email":"%s","phone":"","documentNumber":""}
					""".formatted(email))).andExpect(status().isOk()).andReturn();
			assertThat(updated.getResponse().getCookie("XSRF-TOKEN")).isNull();
		}
	}

	@Test
	void successfulAuthenticationAndLogoutClearThePreviousCsrfCookie() throws Exception {
		String email = "csrf-boundary-" + UUID.randomUUID() + "@flowerdetails.test";
		var beforeRegistration = com.flower_details.support.CsrfTestToken.obtain(mockMvc);
		var registered = mockMvc.perform(post("/api/auth/register").cookie(beforeRegistration.cookie())
				.contentType(MediaType.APPLICATION_JSON).content("""
				{"names":"Cliente","lastNames":"Demo","email":"%s","password":"Password123","termsAccepted":true,"termsVersion":"2026-10-22"}
				""".formatted(email))).andExpect(status().isCreated()).andReturn();
		assertThat(registered.getResponse().getCookie("XSRF-TOKEN").getMaxAge()).isZero();

		var beforeLogin = com.flower_details.support.CsrfTestToken.obtain(mockMvc);
		var loggedIn = mockMvc.perform(post("/api/auth/login").cookie(beforeLogin.cookie())
				.contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"%s","password":"Password123"}
				""".formatted(email))).andExpect(status().isOk()).andReturn();
		assertThat(loggedIn.getResponse().getCookie("XSRF-TOKEN").getMaxAge()).isZero();

		var beforeLogout = com.flower_details.support.CsrfTestToken.obtain(mockMvc);
		var loggedOut = mockMvc.perform(post("/api/auth/logout")
				.cookie(loggedIn.getResponse().getCookie(ACCESS_COOKIE_NAME), beforeLogout.cookie())
				.header(beforeLogout.headerName(), beforeLogout.token()))
				.andExpect(status().isNoContent()).andReturn();
		assertThat(loggedOut.getResponse().getCookie("XSRF-TOKEN").getMaxAge()).isZero();
	}

	@Test
	void rejectsHostileOriginsAndExposedConfigurationPaths() throws Exception {
		mockMvc.perform(options("/api/auth/login").header(HttpHeaders.ORIGIN, "https://attacker.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(status().isForbidden());
		for (String path : java.util.List.of("/.env", "/.git/config", "/application.properties", "/actuator/env", "/actuator/configprops")) {
			mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
		}
	}

	@Test
	void logoutRevokesCopiedCookieAndBearerToken() throws Exception {
		String email = "logout-replay-" + UUID.randomUUID() + "@flowerdetails.test";
		var result = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
				.content("""
				{"names":"Cliente","lastNames":"Demo","email":"%s","password":"Password123","termsAccepted":true,"termsVersion":"2026-10-22"}
				""".formatted(email))).andExpect(status().isCreated()).andReturn();
		Cookie access = result.getResponse().getCookie(ACCESS_COOKIE_NAME);
		mockMvc.perform(get("/actuator/metrics").cookie(access)).andExpect(status().isForbidden());
		var csrf = com.flower_details.support.CsrfTestToken.obtain(mockMvc);
		mockMvc.perform(post("/api/auth/logout").cookie(access, csrf.cookie()).header(csrf.headerName(), csrf.token()))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/me").cookie(access)).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access.getValue()))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void httpsResponsesHaveBrowserSecurityHeaders() throws Exception {
		mockMvc.perform(get("/api/categories").secure(true))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("X-Frame-Options", "DENY"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().exists("Strict-Transport-Security"));
	}

	@Test
	void csrfEndpointReturnsTheSameTokenStoredInCookieForSpaClients() throws Exception {
		MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
				.andReturn();

		Cookie csrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		String responseToken = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.token");

		assertThat(csrfCookie).isNotNull();
		assertThat(responseToken).isEqualTo(csrfCookie.getValue());
	}

	@Test
	void registerSetsHttpOnlyCookieWithoutExposingJwtInBody() throws Exception {
		String email = "cliente-" + UUID.randomUUID() + "@flowerdetails.test";
		String documentNumber = "DOC" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

		MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "names": "Cliente",
								  "lastNames": "Demo",
								  "email": "%s",
								  "password": "Password123",
								  "phone": "0999999999",
								  "documentNumber": "%s",
								  "termsAccepted": true,
								  "termsVersion": "2026-10-22"
								}
								""".formatted(email, documentNumber)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.user.email").value(email))
				.andExpect(jsonPath("$.user.names").value("Cliente"))
				.andExpect(jsonPath("$.user.lastNames").value("Demo"))
				.andReturn();

		String setCookie = String.join("; ", registerResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE));
		String responseBody = registerResult.getResponse().getContentAsString();
		Cookie accessCookie = registerResult.getResponse().getCookie(ACCESS_COOKIE_NAME);

		assertThat(setCookie)
				.contains(ACCESS_COOKIE_NAME + "=")
				.contains("HttpOnly")
				.contains("SameSite=Lax")
				.doesNotContain("Secure");
		assertThat(responseBody).doesNotContain("accessToken");
		assertThat(accessCookie).isNotNull();
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM terms_acceptances WHERE context = 'REGISTRATION' AND terms_version = '2026-10-22' AND user_id = (SELECT id FROM users WHERE email = ?)", Integer.class, email)).isEqualTo(1);

		mockMvc.perform(get("/api/me").cookie(accessCookie))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.names").value("Cliente"));
	}

	@Test
	void registrationRequiresCurrentTermsWithoutCreatingAnAccount() throws Exception {
		String email = "no-terms-" + UUID.randomUUID() + "@flowerdetails.test";
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"names":"Cliente","lastNames":"Demo","email":"%s","password":"Password123","termsAccepted":false,"termsVersion":"2026-10-22"}
						""".formatted(email)))
				.andExpect(status().isBadRequest());
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email)).isZero();
	}

	@Test
	void registrationRejectsAnOutdatedTermsVersion() throws Exception {
		String email = "old-terms-" + UUID.randomUUID() + "@flowerdetails.test";
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"names":"Cliente","lastNames":"Demo","email":"%s","password":"Password123","termsAccepted":true,"termsVersion":"2025-01-01"}
						""".formatted(email)))
				.andExpect(status().isBadRequest());
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email)).isZero();
	}

	@Test
	void registerRejectsAWeakPassword() throws Exception {
		mockMvc.perform(post("/api/auth/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{
							  "names": "Cliente",
							  "lastNames": "Demo",
							  "email": "weak-%s@flowerdetails.test",
							  "password": "solominsculas123"
							}
							""".formatted(UUID.randomUUID())))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.validationErrors.password").exists());
	}

	@Test
	void logoutClearsAccessTokenCookie() throws Exception {
		MvcResult logoutResult = mockMvc.perform(post("/api/auth/logout"))
				.andExpect(status().isNoContent())
				.andReturn();

		assertThat(String.join("; ", logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE)))
				.contains(ACCESS_COOKIE_NAME + "=")
				.contains("Max-Age=0")
				.contains("HttpOnly");
	}

	@Test
	void corsAllowsPatchRequestsForOrderWorkflow() throws Exception {
		mockMvc.perform(options("/api/orders/1/status")
						.header(HttpHeaders.ORIGIN, "http://localhost:4200")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH"))
				.andExpect(status().isOk())
				.andExpect(result -> assertThat(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS))
						.contains("PATCH"));
	}

	@Test
	void stateChangingRequestsWithAccessCookieStillNeedCsrfToken() throws Exception {
		Cookie fakeAccessTokenCookie = new Cookie(ACCESS_COOKIE_NAME, "fake-token");

		mockMvc.perform(delete("/api/categories/1")
					.cookie(fakeAccessTokenCookie))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
	}
}
