package com.restogest.backend.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 10, max = 128) String newPassword) {}
    public record UserView(String id, String username, String firstName, String lastName,
                           List<String> roles, String status) {}
    public record AuthResponse(String accessToken, String tokenType, long expiresIn,
                               boolean mustChangePassword, UserView user) {}
    public record MessageResponse(String message) {}
}

