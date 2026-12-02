package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminBootstrapInitializer implements CommandLineRunner {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String name;
    private final String email;
    private final String password;

    public AdminBootstrapInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${campusfix.bootstrap-admin.enabled:false}")
            boolean enabled,
            @Value("${campusfix.bootstrap-admin.name:CampusFix Admin}")
            String name,
            @Value("${campusfix.bootstrap-admin.email:}")
            String email,
            @Value("${campusfix.bootstrap-admin.password:}")
            String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.existsByRole(UserRole.ADMIN)) {
            return;
        }

        if (!enabled) {
            LOGGER.warn(
                    "No Admin account exists. Configure the one-time bootstrap settings to create one.");
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isEmpty()
                || password.length() < 12
                || password.length() > 72) {
            throw new IllegalStateException(
                    "Admin bootstrap requires an email and a 12-72 character password");
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException(
                    "The bootstrap email already belongs to another account");
        }

        User admin = new User();
        admin.setName(name.trim().isEmpty() ? "CampusFix Admin" : name.trim());
        admin.setEmail(normalizedEmail);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(UserRole.ADMIN);
        admin.setActive(true);
        userRepository.save(admin);

        LOGGER.info("Initial Admin account created from bootstrap settings.");
    }
}
