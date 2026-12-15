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

        userRepository.save(new User(
                "Platform Super Administrator",
                "superadmin@biovote.edu",
                passwordEncoder.encode("SuperAdmin@2026"),
                null,
                Role.SUPER_ADMIN,
                AccountStatus.ACTIVE
        ));
        log.info("Bootstrapped initial platform Super Admin account without sample organization data.");
    }
}
