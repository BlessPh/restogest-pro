package com.restogest.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.restogest.backend.administration.domain.User;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.util.ReflectionTestUtils;

class JwtTokenServiceTest {
    private static final String SECRET =
        "jwt-token-service-test-secret-at-least-thirty-two-bytes";

    @Test
    void issuedHs256TokenCanBeDecoded() {
        var properties = new SecurityProperties("restogest-test", Duration.ofHours(8), SECRET);
        var security = new SecurityConfig();
        var service = new JwtTokenService(security.jwtEncoder(properties), properties);
        JwtDecoder decoder = security.jwtDecoder(properties);
        var user = new User("admin", "encoded", "Admin", "Test", Set.of());
        ReflectionTestUtils.setField(user, "id", 42L);

        var issued = service.issue(user);
        var decoded = decoder.decode(issued.value());

        assertThat(decoded.getSubject()).isEqualTo("admin");
        assertThat(decoded.getClaimAsString("uid")).isEqualTo("42");
        assertThat(decoded.getClaimAsStringList("roles")).isEmpty();
        assertThat(decoded.getHeaders().get("alg")).isEqualTo("HS256");
        assertThat(issued.expiresIn()).isEqualTo(Duration.ofHours(8).toSeconds());
    }
}
