package com.flower_details.features.auth.infrastructure.security.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class RedisAuthenticationAttemptRateLimiterIntegrationTests {

	@Container
	static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine")
			.withExposedPorts(6379);

	@Autowired
	private AuthenticationAttemptRateLimiter rateLimiter;

	@Autowired
	private com.flower_details.features.auth.application.service.AccessTokenService accessTokens;

	@Autowired
	private org.springframework.data.redis.core.StringRedisTemplate redis;

	@Test
	void logoutRevocationIsStoredInRealRedisAsHashWithExpiry() throws Exception {
		var user = com.flower_details.features.users.domain.model.User.restore(42L, "audit@example.test", "unused-hash",
				com.flower_details.features.users.domain.model.UserRole.CUSTOMER, true, java.time.Instant.now(), java.time.Instant.now());
		String token = accessTokens.generate(user);
		accessTokens.revoke(token);
		String fingerprint = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
				.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		String key = "flower-details:test:auth-rate-limit:revoked:" + fingerprint;
		assertThat(redis.opsForValue().get(key)).isEqualTo("1");
		assertThat(redis.getExpire(key)).isPositive().isLessThanOrEqualTo(3600);
		redis.delete(key);
	}

	@DynamicPropertySource
	static void configureRedis(DynamicPropertyRegistry registry) {
		registry.add("security.authentication-rate-limit.backend", () -> "redis");
		registry.add("security.authentication-rate-limit.max-attempts", () -> 2);
		registry.add("security.authentication-rate-limit.window-seconds", () -> 60);
		registry.add("spring.data.redis.host", REDIS::getHost);
		registry.add("spring.data.redis.port", REDIS::getFirstMappedPort);
	}

	@Test
	void rateLimitIsAtomicAndCanBeResetAfterSuccessfulAuthentication() {
		String clientKey = "203.0.113.10";

		assertThat(rateLimiter.tryConsume(clientKey).allowed()).isTrue();
		assertThat(rateLimiter.tryConsume(clientKey).allowed()).isTrue();
		RateLimitDecision rejected = rateLimiter.tryConsume(clientKey);
		assertThat(rejected.allowed()).isFalse();
		assertThat(rejected.retryAfterSeconds()).isPositive();

		rateLimiter.reset(clientKey);
		assertThat(rateLimiter.tryConsume(clientKey).allowed()).isTrue();
	}
}
