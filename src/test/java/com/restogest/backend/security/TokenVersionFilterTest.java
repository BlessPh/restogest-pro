package com.restogest.backend.security;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.restogest.backend.administration.domain.User;
import com.restogest.backend.administration.repository.UserRepository;
import jakarta.servlet.FilterChain;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

class TokenVersionFilterTest {
    private static final String SECRET =
        "token-version-filter-test-secret-at-least-thirty-two-bytes";

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void acceptsLongTokenVersionProducedByJwtDecoder() throws Exception {
        var properties = new SecurityProperties("restogest-test", Duration.ofHours(8), SECRET);
        var security = new SecurityConfig();
        var user = new User("admin", "encoded", "Admin", "Test", Set.of());
        ReflectionTestUtils.setField(user, "id", 42L);
        var issued = new JwtTokenService(security.jwtEncoder(properties), properties).issue(user);
        var decoded = security.jwtDecoder(properties).decode(issued.value());
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(decoded));

        UserRepository users = mock(UserRepository.class);
        when(users.findByUsernameIgnoreCase("admin")).thenReturn(Optional.of(user));
        FilterChain chain = mock(FilterChain.class);
        var filter = new TokenVersionFilter(users, new RestAuthenticationEntryPoint());
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, chain);

        verify(chain).doFilter(request, response);
    }
}
