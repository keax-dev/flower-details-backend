package com.flower_details.features.auth.infrastructure.security.cookie;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class AuthCookieManagerTest {
    @Test void productionCookieIsSecureHttpOnlyAndExpires() {
        var manager = new AuthCookieManager(new AuthCookieProperties("access", true, "Strict", "/", ""));
        String cookie = manager.createAccessTokenCookie("test-value", 60).toString();
        assertThat(cookie).contains("Secure", "HttpOnly", "SameSite=Strict", "Max-Age=60", "Path=/").doesNotContain("Domain=");
        assertThat(manager.clearAccessTokenCookie().toString()).contains("Max-Age=0", "Secure", "HttpOnly");
    }
}
