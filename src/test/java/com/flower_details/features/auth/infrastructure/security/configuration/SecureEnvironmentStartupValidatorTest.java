package com.flower_details.features.auth.infrastructure.security.configuration;

import com.flower_details.features.auth.infrastructure.security.cookie.AuthCookieProperties;
import com.flower_details.features.auth.infrastructure.security.jwt.JwtProperties;
import com.flower_details.features.auth.infrastructure.security.ratelimit.AuthenticationRateLimitProperties;
import com.flower_details.features.users.infrastructure.bootstrap.AdminBootstrapProperties;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SecureEnvironmentStartupValidatorTest {
    @Test void rejectsMixedProfilesDebugAndExampleSecretsBeforeConnectingToRedis() {
        var environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        var factory = mock(RedisConnectionFactory.class);
        environment.setActiveProfiles("prod", "dev");
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("combinar");
        environment.setActiveProfiles("prod");
        environment.getPropertySources().addFirst(new MapPropertySource("audit", Map.of("debug", "true")));
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Debug");
        environment.getPropertySources().remove("audit");
        assertThatThrownBy(() -> validator(environment, factory, "replace-with-a-long-random-secret-of-at-least-32-bytes").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("aleatorio");
        verifyNoInteractions(factory);
    }

    private SecureEnvironmentStartupValidator validator(StandardEnvironment environment, RedisConnectionFactory factory, String secret) {
        return new SecureEnvironmentStartupValidator(new AuthCookieProperties("access", true, "Lax", "/", ""),
                new CorsProperties("https://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "redis", "audit:"),
                new AdminBootstrapProperties(false, "Admin", "Test", "admin@example.test", ""), factory, environment,
                new JwtProperties(secret, 60, "issuer", "audience"));
    }
}
