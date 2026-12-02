package com.campusfix.CampusFix;

import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.UserRepository;
import com.campusfix.CampusFix.service.AdminPasswordResetInitializer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminPasswordResetInitializerTests {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void disabledResetDoesNotLookUpOrChangeAnAccount() {
        AdminPasswordResetInitializer initializer =
                new AdminPasswordResetInitializer(
                        userRepository, passwordEncoder, false, "", "");

        initializer.run();

        verify(userRepository, never()).findByEmail(any());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resetChangesPasswordOnlyForAnExistingActiveAdmin() {
        User admin = new User();
        admin.setRole(UserRole.ADMIN);
        admin.setPassword("old-hash");
        when(userRepository.findByEmail("admin@example.test"))
                .thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("new-secure-password", "old-hash"))
                .thenReturn(false);
        when(passwordEncoder.encode("new-secure-password"))
                .thenReturn("new-hash");

        AdminPasswordResetInitializer initializer =
                new AdminPasswordResetInitializer(
                        userRepository,
                        passwordEncoder,
                        true,
                        "ADMIN@EXAMPLE.TEST",
                        "new-secure-password");

        initializer.run();

        verify(userRepository).save(admin);
        org.junit.jupiter.api.Assertions.assertEquals(
                "new-hash", admin.getPassword());
    }

    @Test
    void resetRejectsAnExistingNonAdminAccount() {
        User student = new User();
        student.setRole(UserRole.STUDENT);
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(student));

        AdminPasswordResetInitializer initializer =
                new AdminPasswordResetInitializer(
                        userRepository,
                        passwordEncoder,
                        true,
                        "student@example.test",
                        "new-secure-password");

        assertThrows(IllegalStateException.class, initializer::run);
        verify(userRepository, never()).save(any(User.class));
    }
}
