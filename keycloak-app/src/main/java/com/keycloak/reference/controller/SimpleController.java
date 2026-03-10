package com.keycloak.reference.controller;


import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;


@RestController
@RequestMapping ("/api")
public class SimpleController {

    @GetMapping("/public")
    public String publicEndpoint() {
        return "This is public!";
    }

    @GetMapping("/protected")
    public String protectedEndpoint(@AuthenticationPrincipal Jwt jwt) {
        return "This is protected! You need a valid token. Your JWT subject: " + jwt.getSubject();
    }


    @GetMapping("/secure")
    public Map<String, Object> secureEndpoint(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "message", "You accessed a secure endpoint!",
                "jwt_subject", jwt.getSubject(),
                "claims", jwt.getClaims()
        );
    }

    // Enforce access by ROLE (realm or client, see note below)
    @GetMapping("/role-access-spring")
    @PreAuthorize("hasAuthority('ROLE_api-reader')") // checks for realm role
    public String onlyApiReaderRole() {
        return "You have the api-reader role!";
    }

    // Manual parsing of JWT claims to check for a client role
    @GetMapping("/client-role-endpoint")
    @SuppressWarnings("unchecked")
    public String onlyClientRole(@AuthenticationPrincipal Jwt jwt) {
        // Check client-specific roles in resource_access map
        List<String> clientRoles = jwt.getClaim("resource_access") != null ?
                ((Map<String, java.util.Map<String, List<String>>>) jwt.getClaim("resource_access"))
                        .getOrDefault("demo-api", java.util.Map.of())
                        .getOrDefault("roles", List.of())
                : List.of();
        if (!clientRoles.contains("api-reader")) {
            throw new org.springframework.security.access.AccessDeniedException("Missing required client role!");
        }
        return "You are a client role member!";
    }
}
