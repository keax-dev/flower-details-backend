package com.flower_details.features.auth.infrastructure.security.jwt;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceSecurityTest {
    private static final String SECRET = "test-only-security-audit-secret-at-least-32-bytes";
    private final RevokedAccessTokenStore store = new RevokedAccessTokenStore(null,
            new com.flower_details.features.auth.infrastructure.security.ratelimit.AuthenticationRateLimitProperties(10, 60, "memory", "test:"));
    private final JwtTokenService service = new JwtTokenService(new JwtProperties(SECRET, 60, "issuer", "audience"), new ObjectMapper(), store);

    @Test void revokedTokenCannotBeReplayed() throws Exception {
        long now = Instant.now().getEpochSecond();
        String token = token("HS256", now - 1, now + 60);
        assertThat(service.validate(token)).isPresent();
        service.revoke(token);
        assertThat(service.validate(token)).isEmpty();
    }

    @Test void rejectsInvalidHeadersAndClaimsEvenWithValidSignature() throws Exception {
        long now = Instant.now().getEpochSecond();
        assertThat(service.validate(token("HS256", now - 1, now + 60))).isPresent();
        assertThat(service.validate(token("none", now - 1, now + 60))).isEmpty();
        assertThat(service.validate(token("HS512", now - 1, now + 60))).isEmpty();
        assertThat(service.validate(token("HS256", now - 60, now - 1))).isEmpty();
        assertThat(service.validate(token("HS256", now + 60, now + 120))).isEmpty();
        assertThat(service.validate(token("HS256", now - 1, now + 60) + ".")).isEmpty();
        assertThat(service.validate("x".repeat(4097))).isEmpty();
        assertThat(service.validate(null)).isEmpty();
    }

    private static String token(String algorithm, long issued, long expires) throws Exception {
        String header = "{\"alg\":\"%s\",\"typ\":\"JWT\"}".formatted(algorithm);
        String claims = "{\"sub\":\"user@example.test\",\"userId\":1,\"role\":\"CUSTOMER\",\"iss\":\"issuer\",\"aud\":\"audience\",\"iat\":%d,\"exp\":%d}".formatted(issued, expires);
        var encoder = Base64.getUrlEncoder().withoutPadding();
        String body = encoder.encodeToString(header.getBytes(StandardCharsets.UTF_8)) + "." + encoder.encodeToString(claims.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return body + "." + encoder.encodeToString(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}
