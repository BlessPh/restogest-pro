package com.restogest.backend.security;

import static com.restogest.backend.security.AuthDtos.*;

import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/login")
    @Operation(security = {}, summary = "Authentification locale")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) { return auth.login(request); }

    @PostMapping("/logout")
    public MessageResponse logout(Principal principal) {
        auth.logout(principal.getName());
        return new MessageResponse("LOGGED_OUT");
    }

    @GetMapping("/me")
    public UserView me(Principal principal) { return auth.current(principal.getName()); }

    @PostMapping("/change-password")
    public MessageResponse changePassword(Principal principal, @Valid @RequestBody ChangePasswordRequest request) {
        auth.changePassword(principal.getName(), request);
        return new MessageResponse("PASSWORD_CHANGED");
    }
}

