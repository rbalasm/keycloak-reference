package com.keycloak.reference.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SimpleControllerTest {
    private final SimpleController controller = new SimpleController();

    @Test
    public void testPublicEndpoint() {
        assertEquals("This is public!", controller.publicEndpoint());
    }

    @Test
    public void testProtectedEndpoint() {
        Jwt mockJwt = Jwt.withTokenValue("fake")
                .header("alg", "none")
                .claim("sub", "alice")
                .build();

        String result = controller.protectedEndpoint(mockJwt);
        assertTrue(result.contains("alice"));
    }
}
