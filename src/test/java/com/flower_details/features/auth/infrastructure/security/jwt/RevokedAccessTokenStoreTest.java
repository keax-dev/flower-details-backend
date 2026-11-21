package com.flower_details.features.auth.infrastructure.security.jwt;

import com.flower_details.features.auth.infrastructure.security.ratelimit.AuthenticationRateLimitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import java.time.Duration;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class RevokedAccessTokenStoreTest {
    @Test void sharesHashedRevocationsThroughRedisWithAnExpiry() {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var properties = new AuthenticationRateLimitProperties(10, 60, "redis", "test:");
        var firstNode = new RevokedAccessTokenStore(redis, properties);
        firstNode.revoke("sensitive-token", Duration.ofSeconds(60));
        var key = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(values).set(key.capture(), eq("1"), eq(Duration.ofSeconds(60)));
        assertThat(key.getValue()).matches("test:revoked:[0-9a-f]{64}").doesNotContain("sensitive-token");
        when(redis.hasKey(key.getValue())).thenReturn(true);
        assertThat(new RevokedAccessTokenStore(redis, properties).contains("sensitive-token")).isTrue();
    }
}
