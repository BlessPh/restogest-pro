package com.restogest.backend.administration.api;

import static com.restogest.backend.administration.dto.AdministrationDtos.*;

import com.restogest.backend.administration.service.AdministrationService;
import com.restogest.backend.security.AuthDtos.MessageResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AdministrationController {
    private final AdministrationService administration;

    public AdministrationController(AdministrationService administration) { this.administration = administration; }

    @GetMapping("/users") @PreAuthorize("hasRole('ADMIN')")
    public Page<UserResponse> list(Pageable pageable) { return administration.list(pageable); }

    @PostMapping("/users") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasRole('ADMIN')")
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) { return administration.create(request); }

    @GetMapping("/users/{id}") @PreAuthorize("hasRole('ADMIN')")
    public UserResponse get(@PathVariable long id) { return administration.get(id); }

    @PutMapping("/users/{id}") @PreAuthorize("hasRole('ADMIN')")
    public UserResponse update(@PathVariable long id, @Valid @RequestBody UpdateUserRequest request) {
        return administration.update(id, request);
    }

    @PutMapping("/users/{id}/roles") @PreAuthorize("hasRole('ADMIN')")
    public UserResponse roles(@PathVariable long id, @Valid @RequestBody SetRolesRequest request) {
        return administration.setRoles(id, request);
    }

    @PatchMapping("/users/{id}/status") @PreAuthorize("hasRole('ADMIN')")
    public UserResponse status(@PathVariable long id, @Valid @RequestBody StatusRequest request) {
        return administration.setStatus(id, request);
    }

    @PostMapping("/users/{id}/reset-password") @PreAuthorize("hasRole('ADMIN')")
    public MessageResponse reset(@PathVariable long id, @Valid @RequestBody ResetPasswordRequest request) {
        administration.resetPassword(id, request);
        return new MessageResponse("PASSWORD_RESET");
    }

    @GetMapping("/roles")
    public List<RoleResponse> roles() { return administration.listRoles(); }
}
