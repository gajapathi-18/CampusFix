package com.campusfix.CampusFix;

import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.service.PublicRegistrationPolicy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PublicRegistrationPolicyTests {

    @Test
    void allowsAnApprovedCampusEmailDomainCaseInsensitively() {
        PublicRegistrationPolicy policy =
                new PublicRegistrationPolicy(true, "campus.example.edu");

        policy.validate("Student@Campus.Example.Edu", UserRole.STUDENT);
    }

    @Test
    void rejectsEmailOutsideTheApprovedDomains() {
        PublicRegistrationPolicy policy =
                new PublicRegistrationPolicy(true, "campus.example.edu");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> policy.validate("student@example.edu", UserRole.STUDENT));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void rejectsPublicRegistrationWhenDisabled() {
        PublicRegistrationPolicy policy =
                new PublicRegistrationPolicy(false, "*");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> policy.validate("student@example.edu", UserRole.STUDENT));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void rejectsPublicRegistrationWhenNoDomainIsConfigured() {
        PublicRegistrationPolicy policy =
                new PublicRegistrationPolicy(true, "");

        assertThrows(
                ResponseStatusException.class,
                () -> policy.validate("student@example.edu", UserRole.STUDENT));
    }

    @Test
    void rejectsPublicStaffRegistration() {
        PublicRegistrationPolicy policy =
                new PublicRegistrationPolicy(true, "*");

        assertThrows(
                ResponseStatusException.class,
                () -> policy.validate("staff@example.edu", UserRole.STAFF));
    }
}
