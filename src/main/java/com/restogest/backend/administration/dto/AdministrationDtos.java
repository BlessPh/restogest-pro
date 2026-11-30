package com.restogest.backend.administration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AdministrationDtos {
    private AdministrationDtos() {}

    public record CreateUserRequest(@NotBlank @Size(max = 80) String username,
                                    @NotBlank @Size(max = 100) String firstName,
                                    @NotBlank @Size(max = 100) String lastName,
                                    @NotBlank @Size(min = 10, max = 128) String temporaryPassword,
                                    @NotEmpty List<String> roles) {}
    public record UpdateUserRequest(@NotBlank @Size(max = 100) String firstName,
                                    @NotBlank @Size(max = 100) String lastName) {}
    public record SetRolesRequest(@NotEmpty List<String> roles) {}
    public record StatusRequest(@NotBlank String status) {}
    public record ResetPasswordRequest(@NotBlank @Size(min = 10, max = 128) String temporaryPassword) {}
    public record UserResponse(String id, String username, String firstName, String lastName,
                               String status, boolean mustChangePassword, List<String> roles) {}
    public record RoleResponse(String code, String label) {}
}

