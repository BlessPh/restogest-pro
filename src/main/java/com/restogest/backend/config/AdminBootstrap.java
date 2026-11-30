package com.restogest.backend.config;

import com.restogest.backend.administration.domain.User;
import com.restogest.backend.administration.repository.RoleRepository;
import com.restogest.backend.administration.repository.UserRepository;
import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private final BootstrapProperties properties;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;

    public AdminBootstrap(BootstrapProperties properties, UserRepository users,
                          RoleRepository roles, PasswordEncoder encoder) {
        this.properties = properties;
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) return;
        if (users.count() != 0) throw new IllegalStateException("Bootstrap refusé: un utilisateur existe déjà");
        if (blank(properties.password()) || properties.password().length() < 10 || blank(properties.secret())
            || properties.secret().length() < 16) {
            throw new IllegalStateException("Bootstrap refusé: mot de passe ou secret de provisionnement invalide");
        }
        var adminRole = roles.findByCode("ADMIN").orElseThrow();
        users.save(new User(properties.username(), encoder.encode(properties.password()),
            "Administrateur", "Initial", Set.of(adminRole)));
    }

    private boolean blank(String value) { return value == null || value.isBlank(); }
}

