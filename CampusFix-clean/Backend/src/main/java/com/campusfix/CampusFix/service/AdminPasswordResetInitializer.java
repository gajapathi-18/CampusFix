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
public class AdminPasswordResetInitializer implements CommandLineRunner {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AdminPasswordResetInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String email;
    private final String password;

    public AdminPasswordResetInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${campusfix.admin-password-reset.enabled:false}")
            boolean enabled,
            @Value("${campusfix.admin-password-reset.email:}")
            String email,
            @Value("${campusfix.admin-password-reset.password:}")
            String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled) {
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isEmpty()
                || password.length() < 12
                || password.length() > 72) {
            throw new IllegalStateException(
                    "Admin password reset requires an email and a 12-72 character password");
        }

        User admin = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "The specified Admin account does not exist"));
        if (admin.getRole() != UserRole.ADMIN || !admin.isActive()) {
            throw new IllegalStateException(
                    "Only an existing active Admin account can be reset");
        }

        if (passwordEncoder.matches(password, admin.getPassword())) {
            LOGGER.info("Configured Admin password is already current.");
            return;
        }

        admin.setPassword(passwordEncoder.encode(password));
        userRepository.save(admin);
        LOGGER.warn(
                "One-time Admin password reset completed. Disable the reset setting and remove its secret.");
    }
}
