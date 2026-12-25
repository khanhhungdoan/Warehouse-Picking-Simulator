package com.picksim.api.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import java.time.Clock;

@Configuration
class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String PLANNER = "PLANNER";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, LoginAttemptLimiter limiter) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/warehouses").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/simulations", "/api/comparisons")
                                .hasAnyRole(ADMIN, PLANNER)
                        .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole(ADMIN, PLANNER)
                        // A new endpoint stays closed until someone decides who may use it.
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .addFilterBefore(new LoginRateLimitFilter(limiter), BasicAuthenticationFilter.class)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // No cookies are used, and POST accepts only JSON, which another website cannot send
                // without a CORS permission that this API never gives. See the threat model in the README.
                .csrf(csrf -> csrf.disable())
                .build();
    }

    /** A separate bean so tests can control time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(UserProperties properties, PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(
                User.withUsername("admin").password(encoder.encode(properties.adminPassword())).roles(ADMIN).build(),
                User.withUsername("planner").password(encoder.encode(properties.plannerPassword())).roles(PLANNER)
                        .build());
    }
}
