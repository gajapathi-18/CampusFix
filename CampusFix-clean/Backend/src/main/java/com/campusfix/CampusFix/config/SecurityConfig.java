package com.campusfix.CampusFix.config;

import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {

    private final String frontendOrigin;

    public SecurityConfig(
            @Value("${campusfix.frontend-origin:http://localhost:5173}")
            String frontendOrigin) {
        this.frontendOrigin = frontendOrigin;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository) {
        return email -> userRepository.findByEmail(email.trim().toLowerCase())
                .map(user -> org.springframework.security.core.userdetails.User
                        .withUsername(user.getEmail())
                        .password(user.getPassword())
                        .authorities("ROLE_" + user.getRole().name())
                        .disabled(!user.isActive())
                        .build())
                .orElseThrow(() ->
                        new UsernameNotFoundException("Invalid email or password"));
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(frontendOrigin));
        configuration.setAllowedMethods(
                List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(
                List.of("Content-Type", "X-XSRF-TOKEN"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository)
            throws Exception {

        http
            .cors(cors -> { })
            .csrf(csrf -> csrf
                    .csrfTokenRepository(
                            CookieCsrfTokenRepository.withHttpOnlyFalse())
                    .csrfTokenRequestHandler(
                            new CsrfTokenRequestAttributeHandler()))
            .securityContext(context -> context
                    .securityContextRepository(securityContextRepository))
            .exceptionHandling(errors -> errors
                    .authenticationEntryPoint((request, response, exception) ->
                            response.sendError(401))
                    .accessDeniedHandler((request, response, exception) ->
                            response.sendError(403)))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/actuator/health", "/actuator/health/**")
                            .permitAll()
                    .requestMatchers(HttpMethod.POST,
                            "/api/users/register",
                            "/api/users/login").permitAll()
                    .requestMatchers(
                            "/api/users/csrf").permitAll()
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")
                    .requestMatchers(
                            "/api/dashboard/admin",
                            "/api/escalations").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/departments")
                            .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/users/maintenance")
                            .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET,
                            "/api/departments/*/maintenance-staff")
                            .hasRole("ADMIN")
                    .requestMatchers("/api/maintenance/**")
                            .hasRole("MAINTENANCE")
                    .requestMatchers(HttpMethod.GET, "/api/complaints")
                            .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/complaints")
                            .hasAnyRole("STUDENT", "STAFF")
                    .requestMatchers(HttpMethod.GET, "/api/complaints/similar")
                            .hasAnyRole("STUDENT", "STAFF")
                    .requestMatchers(HttpMethod.POST,
                            "/api/complaints/*/support",
                            "/api/complaints/*/reopen")
                            .hasAnyRole("STUDENT", "STAFF")
                    .requestMatchers(HttpMethod.POST, "/api/complaints/*/assign")
                            .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PATCH, "/api/complaints/*/status")
                            .hasRole("MAINTENANCE")
                    .requestMatchers(HttpMethod.GET, "/api/complaints/*/assignments")
                            .hasAnyRole("ADMIN", "MAINTENANCE")
                    .requestMatchers(HttpMethod.GET, "/api/complaints/staff/*/assignments")
                            .hasAnyRole("ADMIN", "MAINTENANCE")
                    .requestMatchers(HttpMethod.GET, "/api/feedback")
                            .hasRole("ADMIN")
                    .anyRequest().authenticated())
            .logout(logout -> logout
                    .logoutUrl("/api/users/logout")
                    .logoutSuccessHandler((request, response, authentication) ->
                            response.setStatus(204))
                    .invalidateHttpSession(true)
                    .deleteCookies("JSESSIONID", "XSRF-TOKEN"));

        return http.build();
    }
}
