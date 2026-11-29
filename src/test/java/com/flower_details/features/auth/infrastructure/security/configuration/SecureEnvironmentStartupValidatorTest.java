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

    @Test void rejectsEveryUnsafeSecuritySettingBeforeOpeningARedisConnection() {
        var environment = secureEnvironment();
        var factory = mock(RedisConnectionFactory.class);

        assertThatThrownBy(() -> validator(environment, factory, "change-me-abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("aleatorio");
        assertThatThrownBy(() -> validator(environment, factory, "replace-with-abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("aleatorio");
        assertThatThrownBy(() -> validator(environment, factory, "development-secret-abcdefghijklmnopqrstuvwxyz").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("aleatorio");
        assertThatThrownBy(() -> validator(environment, factory, "test-secret-abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("aleatorio");
        assertThatThrownBy(() -> validator(environment, factory, "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("aleatorio");

        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789", new AuthCookieProperties("access", false, "Lax", "/", ""),
                new CorsProperties("https://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "redis", "audit:"), bootstrap(false)).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Secure");
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789", new AuthCookieProperties("access", true, "Invalid", "/", ""),
                new CorsProperties("https://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "redis", "audit:"), bootstrap(false)).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("same-site");
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789", new AuthCookieProperties("access", true, "Lax", "/", ""),
                new CorsProperties("https://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "memory", "audit:"), bootstrap(false)).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Redis");
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789", new AuthCookieProperties("access", true, "Lax", "/", ""),
                new CorsProperties("http://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "redis", "audit:"), bootstrap(false)).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("HTTPS");
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789", new AuthCookieProperties("access", true, "Lax", "/", ""),
                new CorsProperties("https://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "redis", "audit:"), bootstrap(true)).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("bootstrap");
        verifyNoInteractions(factory);
    }

    @Test void rejectsTraceAndUnsafeLoggerLevels() {
        var environment = secureEnvironment();
        var factory = mock(RedisConnectionFactory.class);
        environment.getPropertySources().addFirst(new MapPropertySource("trace", Map.of("trace", "true")));
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Debug");

        environment.getPropertySources().remove("trace");
        environment.getPropertySources().addFirst(new MapPropertySource("logger", Map.of("logging.level.org.hibernate.SQL", "TRACE")));
        assertThatThrownBy(() -> validator(environment, factory, "abcdefghijklmnopqrstuvwxyz0123456789").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("logs de depuracion");
        verifyNoInteractions(factory);
    }

    private SecureEnvironmentStartupValidator validator(StandardEnvironment environment, RedisConnectionFactory factory, String secret) {
        return validator(environment, factory, secret, new AuthCookieProperties("access", true, "Lax", "/", ""),
                new CorsProperties("https://app.example.com"), new AuthenticationRateLimitProperties(10, 60, "redis", "audit:"), bootstrap(false));
    }

    private SecureEnvironmentStartupValidator validator(StandardEnvironment environment, RedisConnectionFactory factory, String secret,
            AuthCookieProperties cookie, CorsProperties cors, AuthenticationRateLimitProperties rateLimit, AdminBootstrapProperties bootstrap) {
        return new SecureEnvironmentStartupValidator(cookie, cors, rateLimit, bootstrap, factory, environment, new JwtProperties(secret, 60, "issuer", "audience"));
    }

    private StandardEnvironment secureEnvironment() {
        var environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        environment.setActiveProfiles("prod");
        return environment;
    }

    private AdminBootstrapProperties bootstrap(boolean enabled) {
        return new AdminBootstrapProperties(enabled, "Admin", "Test", "admin@example.test", enabled ? "ValidaClave1" : "");
    }
}
