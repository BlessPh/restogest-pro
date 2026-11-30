package com.restogest.backend.sync.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.web.filter.OncePerRequestFilter;

public class CloudReplicaBoundaryFilter extends OncePerRequestFilter {
    private static final List<String> ALLOWED_PREFIXES = List.of(
        "/api/v1/sync/", "/actuator/health"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (ALLOWED_PREFIXES.stream().noneMatch(uri::startsWith)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        chain.doFilter(request, response);
    }
}
