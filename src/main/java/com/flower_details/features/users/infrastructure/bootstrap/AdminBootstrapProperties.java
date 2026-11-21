package com.flower_details.features.users.infrastructure.bootstrap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public record AdminBootstrapProperties(
		@Value("${app.bootstrap.admin.enabled:false}")
		boolean enabled,

		@Value("${app.bootstrap.admin.names:Administrador}")
		String names,

		@Value("${app.bootstrap.admin.last-names:Flower Details}")
		String lastNames,

		@Value("${app.bootstrap.admin.email:admin@flowerdetails.local}")
		String email,

		@Value("${app.bootstrap.admin.password:}")
		String password
) {
	public AdminBootstrapProperties {
		if (enabled && (password == null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
				|| password.codePointCount(0, password.length()) < 10
				|| !password.chars().anyMatch(Character::isUpperCase)
				|| !password.chars().anyMatch(Character::isLowerCase)
				|| !password.chars().anyMatch(Character::isDigit))) {
			throw new IllegalArgumentException("El bootstrap requiere una contrasena explicita de al menos 10 caracteres con mayuscula, minuscula y numero");
		}
	}
}
