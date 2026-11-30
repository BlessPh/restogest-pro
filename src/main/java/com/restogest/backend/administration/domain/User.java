package com.restogest.backend.administration.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new LinkedHashSet<>();

    protected User() {}

    public User(String username, String passwordHash, String firstName, String lastName, Set<Role> roles) {
        this.username = username.toLowerCase(java.util.Locale.ROOT).trim();
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
        this.roles.addAll(roles);
        this.status = UserStatus.ACTIVE;
        this.mustChangePassword = true;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public UserStatus getStatus() { return status; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public int getTokenVersion() { return tokenVersion; }
    public Set<Role> getRoles() { return Set.copyOf(roles); }

    public void revokeTokens() { this.tokenVersion++; }

    public void changePassword(String encodedPassword, boolean mustChangePassword) {
        this.passwordHash = encodedPassword;
        this.mustChangePassword = mustChangePassword;
        revokeTokens();
    }

    public void updateIdentity(String firstName, String lastName) {
        this.firstName = firstName.trim();
        this.lastName = lastName.trim();
    }

    public void replaceRoles(Set<Role> newRoles) {
        if (newRoles.isEmpty()) throw new IllegalArgumentException("Un utilisateur doit avoir au moins un rôle");
        this.roles.clear();
        this.roles.addAll(newRoles);
        revokeTokens();
    }

    public void setStatus(UserStatus status) {
        this.status = status;
        revokeTokens();
    }
}

