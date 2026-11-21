package com.flower_details.features.auth.presentation.controller;

import com.flower_details.features.auth.application.dto.view.AuthResult;
import com.flower_details.features.auth.application.usecase.LoginUseCase;
import com.flower_details.features.auth.application.usecase.RegisterCustomerUseCase;
import com.flower_details.features.auth.infrastructure.security.cookie.AuthCookieManager;
import com.flower_details.features.auth.presentation.dto.request.LoginRequest;
import com.flower_details.features.auth.presentation.dto.request.RegisterCustomerRequest;
import com.flower_details.features.auth.presentation.dto.response.AuthResponse;
import com.flower_details.features.auth.presentation.dto.response.CsrfTokenResponse;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.flower_details.features.auth.application.service.AccessTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

	private final RegisterCustomerUseCase registerCustomerUseCase;
	private final LoginUseCase loginUseCase;
	private final AuthCookieManager authCookieManager;
	private final AccessTokenService accessTokenService;
	private final CsrfTokenRepository csrfTokenRepository;

	@GetMapping("/csrf")
	CsrfTokenResponse csrf(CsrfToken csrfToken) {
		return CsrfTokenResponse.from(csrfToken);
	}

	@PostMapping("/register")
	ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterCustomerRequest request,
			HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
		AuthResult result = registerCustomerUseCase.execute(request.toCommand());
		csrfTokenRepository.saveToken(null, servletRequest, servletResponse);
		return ResponseEntity.status(HttpStatus.CREATED)
				.header(HttpHeaders.SET_COOKIE, authCookieManager.createAccessTokenCookie(
						result.accessToken(),
						result.expiresInSeconds()
				).toString())
				.body(AuthResponse.from(result));
	}

	@PostMapping("/login")
	ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
			HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
		AuthResult result = loginUseCase.execute(request.toCommand());
		csrfTokenRepository.saveToken(null, servletRequest, servletResponse);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, authCookieManager.createAccessTokenCookie(
						result.accessToken(),
						result.expiresInSeconds()
				).toString())
				.body(AuthResponse.from(result));
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
		String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (authorization != null && authorization.startsWith("Bearer ")) {
			accessTokenService.revoke(authorization.substring(7));
		} else {
			authCookieManager.resolveAccessToken(request).ifPresent(accessTokenService::revoke);
		}
		csrfTokenRepository.saveToken(null, request, response);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, authCookieManager.clearAccessTokenCookie().toString())
				.build();
	}
}
