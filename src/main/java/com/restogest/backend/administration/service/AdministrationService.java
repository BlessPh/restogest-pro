package com.restogest.backend.administration.service;

import static com.restogest.backend.administration.dto.AdministrationDtos.*;

import com.restogest.backend.administration.domain.Role;
import com.restogest.backend.administration.domain.User;
import com.restogest.backend.administration.domain.UserStatus;
import com.restogest.backend.administration.repository.RoleRepository;
import com.restogest.backend.administration.repository.UserRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdministrationService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public AdministrationService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable pageable) { return users.findAll(pageable).map(this::response); }

    @Transactional(readOnly = true)
    public UserResponse get(long id) { return response(required(id)); }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        if (users.findByUsernameIgnoreCase(username).isPresent()) throw new IllegalArgumentException("Identifiant déjà utilisé");
        User user = new User(username, passwordEncoder.encode(request.temporaryPassword()),
            request.firstName().trim(), request.lastName().trim(), resolveRoles(request.roles()));
        return response(users.save(user));
    }

    @Transactional
    public UserResponse update(long id, UpdateUserRequest request) {
        User user = required(id);
        user.updateIdentity(request.firstName(), request.lastName());
        return response(user);
    }

    @Transactional
    public UserResponse setRoles(long id, SetRolesRequest request) {
        User user = required(id);
        user.replaceRoles(resolveRoles(request.roles()));
        return response(user);
    }

    @Transactional
    public UserResponse setStatus(long id, StatusRequest request) {
        User user = required(id);
        try { user.setStatus(UserStatus.valueOf(request.status().trim().toUpperCase(Locale.ROOT))); }
        catch (IllegalArgumentException exception) { throw new IllegalArgumentException("Statut utilisateur invalide"); }
        return response(user);
    }

    @Transactional
    public void resetPassword(long id, ResetPasswordRequest request) {
        required(id).changePassword(passwordEncoder.encode(request.temporaryPassword()), true);
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles() {
        return roles.findAll().stream().map(role -> new RoleResponse(role.getCode(), role.getLabel())).toList();
    }

    private Set<Role> resolveRoles(List<String> codes) {
        Set<Role> resolved = new LinkedHashSet<>();
        for (String code : codes) {
            resolved.add(roles.findByCode(code.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Rôle inconnu: " + code)));
        }
        if (resolved.isEmpty()) throw new IllegalArgumentException("Un utilisateur doit avoir au moins un rôle");
        return resolved;
    }

    private User required(long id) { return users.findById(id).orElseThrow(() -> new IllegalArgumentException("Utilisateur inconnu")); }

    private UserResponse response(User user) {
        return new UserResponse(user.getId().toString(), user.getUsername(), user.getFirstName(), user.getLastName(),
            user.getStatus().name(), user.isMustChangePassword(),
            user.getRoles().stream().map(Role::getCode).sorted().toList());
    }
}

