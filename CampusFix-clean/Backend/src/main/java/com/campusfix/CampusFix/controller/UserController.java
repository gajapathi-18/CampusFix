package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.UserRegistrationRequest;
import com.campusfix.CampusFix.dto.UserResponse;
import com.campusfix.CampusFix.dto.LoginRequest;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.service.UserService;
import com.campusfix.CampusFix.service.PublicRegistrationPolicy;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final PublicRegistrationPolicy publicRegistrationPolicy;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy =
            new ChangeSessionIdAuthenticationStrategy();

    public UserController(
            UserService userService,
            PublicRegistrationPolicy publicRegistrationPolicy,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository) {
        this.userService = userService;
        this.publicRegistrationPolicy = publicRegistrationPolicy;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerUser(
            @Valid @RequestBody UserRegistrationRequest request) {

        publicRegistrationPolicy.validate(
                request.getEmail(), request.getRole());
        User user = new User();

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        user.setPhone(request.getPhone());
        user.setRole(request.getRole());

        User savedUser = userService.registerUser(
                user,
                request.getDepartmentId()
        );

        return new UserResponse(savedUser);
    }

    @PostMapping("/maintenance")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerMaintenanceUser(
            @Valid @RequestBody UserRegistrationRequest request) {

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        user.setPhone(request.getPhone());

        User savedUser = userService.registerMaintenanceUser(
                user, request.getDepartmentId());

        return new UserResponse(savedUser);
    }

    @PostMapping("/login")
    public UserResponse loginUser(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        request.getEmail(), request.getPassword()));

        sessionAuthenticationStrategy.onAuthentication(
                authentication, servletRequest, servletResponse);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(
                context, servletRequest, servletResponse);

        User user = userService.getUserByEmail(authentication.getName());
        return new UserResponse(user);
    }

    @GetMapping("/csrf")
    public CsrfToken csrfToken(CsrfToken csrfToken) {
        return csrfToken;
    }

    @GetMapping("/me")
    public UserResponse getCurrentUser(Authentication authentication) {
        User user = userService.getUserByEmail(authentication.getName());
        return new UserResponse(user);
    }
}
