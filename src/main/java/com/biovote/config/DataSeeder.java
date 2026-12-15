package com.biovote.config;

import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Clean environment bootstrap:
 * Never seeds sample organizations (BCET), voters, elections, or ballots.
 * Only ensures a platform Super Admin exists if an empty database is started with seeding enabled.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final BioVoteProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(BioVoteProperties properties,
                      UserRepository userRepository,
                      PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!properties.getSeed().isEnabled()) {
            return;
        }
        if (userRepository.countByRole(Role.SUPER_ADMIN) > 0) {
            log.debug("Super Admin already present; skipping bootstrap.");
            return;
        }

        String rawPassword = properties.getSeed().getSuperAdminPassword();
        if (rawPassword == null || rawPassword.isBlank()) {
            log.warn("Super Admin bootstrap skipped: biovote.seed.super-admin-password (BIOVOTE_SUPER_ADMIN_PASSWORD) is not configured.");
            return;
        }

        String name = properties.getSeed().getSuperAdminName();
        String email = properties.getSeed().getSuperAdminEmail();
        userRepository.save(new User(
                name != null && !name.isBlank() ? name.trim() : "Platform Super Administrator",
                email != null && !email.isBlank() ? email.trim().toLowerCase() : "superadmin@biovote.edu",
                passwordEncoder.encode(rawPassword),
                null,
                Role.SUPER_ADMIN,
                AccountStatus.ACTIVE
        ));
        log.info("Bootstrapped initial platform Super Admin account without sample organization data.");
    }
}
