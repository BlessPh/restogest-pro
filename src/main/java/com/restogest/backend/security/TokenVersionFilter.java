package com.restogest.backend.security;

import com.restogest.backend.administration.domain.UserStatus;
import com.restogest.backend.administration.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class TokenVersionFilter extends OncePerRequestFilter {
    private final UserRepository users;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;

    public TokenVersionFilter(UserRepository users, RestAuthenticationEntryPoint authenticationEntryPoint) {
        this.users = users;
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt && authentication.isAuthenticated()) {
            Number version = jwt.getToken().getClaim("ver");
            var user = users.findByUsernameIgnoreCase(jwt.getName()).orElse(null);
            if (user == null || user.getStatus() != UserStatus.ACTIVE || version == null
                || version.intValue() != user.getTokenVersion()) {
                SecurityContextHolder.clearContext();
                authenticationEntryPoint.commence(request, response,
                    new BadCredentialsException("Jeton révoqué"));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}

