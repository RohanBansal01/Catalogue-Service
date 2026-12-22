package com.solveda.catalogueservice;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain api(HttpSecurity http,
            @Value("${catalogue.admin-token}") String admin,
            @Value("${catalogue.reader-token}") String reader) throws Exception {
        if (!admin.matches("[a-zA-Z0-9_-]{32,}") || !reader.matches("[a-zA-Z0-9_-]{32,}")
                || admin.equals(reader)) {
            throw new IllegalStateException("Configure distinct, random catalogue tokens (32+ URL-safe characters)");
        }
        return http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Only explicit Authorization headers are accepted, never session cookies.
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/**").authenticated()
                        .anyRequest().hasRole("ADMIN"))
                .oauth2ResourceServer(server -> server.opaqueToken(o -> o.introspector(token -> {
                    String role;
                    if (matches(admin, token)) role = "ADMIN";
                    else if (matches(reader, token)) role = "READER";
                    else throw new BadOpaqueTokenException("Invalid bearer token");
                    return new DefaultOAuth2AuthenticatedPrincipal(role, Map.of("sub", role),
                            List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                })))
                .build();
    }

    private static boolean matches(String expected, String actual) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}
