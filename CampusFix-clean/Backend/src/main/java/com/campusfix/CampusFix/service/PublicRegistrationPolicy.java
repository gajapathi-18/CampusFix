package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.enums.UserRole;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class PublicRegistrationPolicy {

    private final boolean enabled;
    private final Set<String> allowedDomains;

    public PublicRegistrationPolicy(
            @Value("${campusfix.registration.public-enabled:true}")
            boolean enabled,
            @Value("${campusfix.registration.allowed-domains:*}")
            String allowedDomains) {
        this.enabled = enabled;
        this.allowedDomains = Arrays.stream(allowedDomains.split(","))
                .map(String::trim)
                .filter(domain -> !domain.isEmpty())
                .map(domain -> domain.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public void validate(String email, UserRole role) {
        if (!enabled) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Public registration is disabled; contact a campus administrator");
        }
        if (role != UserRole.STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Staff accounts must be provisioned by a campus administrator");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        int separator = normalizedEmail.lastIndexOf('@');
        String domain = separator < 0
                ? ""
                : normalizedEmail.substring(separator + 1);
        if (allowedDomains.contains("*") || allowedDomains.contains(domain)) {
            return;
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Registration is limited to approved campus email domains");
    }
}
