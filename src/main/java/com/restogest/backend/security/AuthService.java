package com.restogest.backend.security;

import static com.restogest.backend.security.AuthDtos.*;

import com.restogest.backend.administration.domain.User;
import com.restogest.backend.administration.repository.UserRepository;
import jakarta.transaction.Transactional;
import java.util.Locale;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final JwtTokenService tokens;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthenticationManager authenticationManager, UserRepository users,
                       JwtTokenService tokens, PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, request.password()));
        User user = required(username);
        var token = tokens.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresIn(), user.isMustChangePassword(), view(user));
    }

    @Transactional
    public void logout(String username) {
        required(username).revokeTokens();
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = required(username);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Mot de passe actuel incorrect");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()), false);
    }

    public UserView current(String username) { return view(required(username)); }

    private User required(String username) {
        return users.findByUsernameIgnoreCase(username)
            .orElseThrow(() -> new IllegalArgumentException("Utilisateur inconnu"));
    }

    private UserView view(User user) {
        return new UserView(user.getId().toString(), user.getUsername(), user.getFirstName(), user.getLastName(),
            user.getRoles().stream().map(role -> role.getCode()).sorted().toList(), user.getStatus().name());
    }
}

