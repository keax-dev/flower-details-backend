package com.flower_details.features.auth.infrastructure.security.jwt;

import com.flower_details.features.auth.infrastructure.security.ratelimit.AuthenticationRateLimitProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RevokedAccessTokenStore {

    private final StringRedisTemplate redis;
    private final AuthenticationRateLimitProperties properties;
    private final Map<String, Instant> local = new ConcurrentHashMap<>();

    public RevokedAccessTokenStore(StringRedisTemplate redis, AuthenticationRateLimitProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    boolean contains(String token) {
        String key = key(token);
        if ("redis".equals(properties.backend())) return Boolean.TRUE.equals(redis.hasKey(key));
        Instant expiration = local.get(key);
        return expiration != null && expiration.isAfter(Instant.now());
    }

    void revoke(String token, Duration lifetime) {
        String key = key(token);
        if ("redis".equals(properties.backend())) {
            redis.opsForValue().set(key, "1", lifetime);
        } else {
            Instant now = Instant.now();
            local.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
            local.put(key, now.plus(lifetime));
        }
    }

    private String key(String token) {
        try {
            return properties.redisKeyPrefix() + "revoked:" + HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
