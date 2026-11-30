package com.restogest.backend.sync.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.restogest.backend.sync.config.SyncProperties;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class SyncSecurityFiltersTest {
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesValidServiceToken() throws Exception {
        String token = "s".repeat(32);
        SyncTokenAuthenticationFilter filter = new SyncTokenAuthenticationFilter(properties(token));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/sync/events");
        request.addHeader("X-Restogest-Sync-Token", token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
            .extracting(Object::toString).containsExactly("ROLE_SYNC_CLIENT");
    }

    @Test
    void doesNotAuthenticateInvalidServiceToken() throws Exception {
        SyncTokenAuthenticationFilter filter = new SyncTokenAuthenticationFilter(properties("s".repeat(32)));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/sync/events");
        request.addHeader("X-Restogest-Sync-Token", "wrong");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void cloudBoundaryHidesBusinessRoutes() throws Exception {
        CloudReplicaBoundaryFilter filter = new CloudReplicaBoundaryFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(404);
    }

    private SyncProperties properties(String token) {
        return new SyncProperties(false, "cloud", null, token, 50, 5000,
            Duration.ofMinutes(2), Duration.ofSeconds(10), Duration.ofMinutes(30), 12,
            Duration.ofSeconds(5), Duration.ofSeconds(20), false);
    }
}
