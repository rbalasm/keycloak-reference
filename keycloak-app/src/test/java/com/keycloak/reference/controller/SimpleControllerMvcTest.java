package com.keycloak.reference.controller;

import com.keycloak.reference.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SimpleController.class)
@Import(SecurityConfig.class)
public class SimpleControllerMvcTest {

    @Autowired
    private MockMvc mockMvc;

    // Mock the JwtDecoder bean so Spring Security passes JWT validation
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    @DisplayName("Public endpoint open to all")
    public void testPublicEndpoint() throws Exception {
        mockMvc.perform(get("/api/public"))
                .andExpect(status().isOk())
                .andExpect(content().string("This is public!"));
    }

    @Test
    @DisplayName("Protected endpoint requires JWT")
    public void testProtectedEndpointWithToken() throws Exception {
        Jwt jwt = buildJwt("bob");
        // Any token—JwtDecoder mocked
        when(jwtDecoder.decode(anyString())).thenReturn(jwt);

        mockMvc.perform(get("/api/protected")
                        .header("Authorization", "Bearer any-token-value"))
                .andExpect(status().isOk())
                .andExpect(content().string("This is protected! You need a valid token. Your JWT subject: bob"));
    }

    @Test
    @DisplayName("Protected endpoint - no token = 401")
    void testProtectedEndpointWithoutToken() throws Exception {
        mockMvc.perform(get("/api/protected"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void secureEndpoint_withValidJwt_returnsClaims() throws Exception {
        Jwt jwt = new Jwt(
                "mock-token-value",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                new HashMap<>(Map.of(
                        "sub", "service-account-my-api",
                        "preferred_username", "service-account-my-api",
                        "azp", "my-api"
                ))
        );
        when(jwtDecoder.decode("mock-token-value")).thenReturn(jwt);

        mockMvc.perform(get("/api/secure")
                        .header("Authorization", "Bearer mock-token-value"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jwt_subject", is("service-account-my-api")))
                .andExpect(jsonPath("$.message", is("You accessed a secure endpoint!")))
                .andExpect(jsonPath("$.claims.sub", is("service-account-my-api")))
                .andExpect(jsonPath("$.claims.azp", is("my-api")));
    }

    @Test
    void secureEndpoint_noToken_unauthorized() throws Exception {
        mockMvc.perform(get("/api/secure"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void secureEndpoint_accessTokenIncludesRoles() throws Exception {
        Jwt mockJwt = new Jwt(
                "mock-token",
                Instant.now(),
                Instant.now().plusSeconds(900),
                Map.of("alg", "RS256"),
                Map.of(
                        "sub", "service-account-my-api",
                        "realm_access", Map.of("roles", List.of("api-user", "api-admin")),
                        "resource_access", Map.of("my-api", Map.of("roles", List.of("special-api-client-role")))
                )
        );
        when(jwtDecoder.decode("mock-token")).thenReturn(mockJwt);

        mockMvc.perform(get("/api/secure").header("Authorization", "Bearer mock-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claims.realm_access.roles", hasItems("api-user", "api-admin")))
                .andExpect(jsonPath("$.claims.resource_access.my-api.roles", hasItem("special-api-client-role")));
    }


    @Test
    void accessGranted_whenApiReaderAuthorityPresent() throws Exception {
        mockMvc.perform(get("/api/role-access-spring")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_api-reader"))
                        ))
                .andExpect(status().isOk())
                .andExpect(content().string("You have the api-reader role!"));
    }

    @Test
    void accessDenied_whenWrongAuthorityPresent() throws Exception {
        mockMvc.perform(get("/api/role-access-spring")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_test"))
                        ))
                .andExpect(status().isForbidden());
    }

    @Test
    void accessDenied_whenJwtMissing() throws Exception {
        mockMvc.perform(get("/api/role-access-spring"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void granted_whenApiReaderRolePresent() throws Exception {
        Jwt jwt = buildJwtWithClientRoles(List.of("api-reader"));
        mockMvc.perform(get("/api/client-role-endpoint")
                        .with(SecurityMockMvcRequestPostProcessors.jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(content().string("You are a client role member!"));
    }

    @Test
    void forbidden_whenWrongRolePresent() throws Exception {
        Jwt jwt = buildJwtWithClientRoles(List.of("some-other-role"));
        mockMvc.perform(get("/api/client-role-endpoint")
                        .with(SecurityMockMvcRequestPostProcessors.jwt().jwt(jwt)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthorized_whenJwtMissing() throws Exception {
        mockMvc.perform(get("/api/client-role-endpoint"))
                .andExpect(status().isUnauthorized());
    }

    private Jwt buildJwt(String subject) {
        return Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .claim("sub", subject)
                .claim("scope", "openid")
                .claim("iss", "http://localhost:9090/realms/demo-realm")
                .claim("aud", Collections.singletonList("demo-api"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }

    private Jwt buildJwtWithClientRoles(List<String> roles) {
        return new Jwt(
                "mock-token",
                Instant.now(),
                Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"),
                Map.of(
                        "sub", "service-account-demo-api",
                        "resource_access", Map.of(
                                "demo-api", Map.of("roles", roles)
                        )
                )
        );
    }
}
