# Keycloak Demo API

This is a minimal Spring Boot 3.2+ OAuth2 Resource Server protected by [Keycloak](https://www.keycloak.org/), for testing M2M and user-driven OAuth2 flows.

## Features

- Secures REST endpoints using Keycloak JWTs (OAuth2 access tokens)
- Basic public and protected endpoints
- Ready for demo-realm, demo-api client setup (see below)

## Requirements

- Java 17+
- Maven 3.9+
- Keycloak 26.4.7 running locally (see below)

## Quickstart

### 1. Start Keycloak (locally, Docker)

```bash
docker run --name keycloak-demo -p 9090:8080 -e KEYCLOAK_ADMIN=admin -e KEYCLOAK_ADMIN_PASSWORD=admin quay.io/keycloak/keycloak:26.4.7 start-dev
```

### 2. Configure Keycloak

- Create `demo-realm`
- Create `client demo-api` (confidential, service account enabled)
- Create role `user-role`
- Create user `test-user` with password, assign role

### 3. Run API

```bash
mvn spring-boot:run
# or
./mvnw spring-boot:run
```

### 4. Endpoints

- GET `/api/public` — No auth required
- GET `/api/protected` — OAuth2/JWT required (see "Testing JWT" below)

### 5. OAuth2 JWT Testing
- Password Grant (`test-user`):

```
curl -k -X POST http://localhost:9090/realms/demo-realm/protocol/openid-connect/token \ 
    -d "grant_type=password&client_id=demo-api&client_secret=<client-secret>&username=test-user&password=password"
    
1. Replace `<client-secret>` (see Keycloak client "Credentials" tab)
2. The `access_token` field is your JWT    
```


- Test `/api/protected` endpoint

```
export TOKEN=<access_token>
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/protected
Inspect token: Copy/paste into jwt.io
```


2. README Section: Client Credentials + JWT Signature Validation
   🔐 Authenticating With Client Credentials
   Enabling M2M (Machine-to-Machine) Authentication
   Enable Service Account for Client

Go to Keycloak Admin → Clients → [your-api-client] → Settings.
Check “Service accounts roles” (or similarly named in latest Keycloak).
Ensure "Client authentication" is on.
Obtain Client Secret

Tab: Credentials → Copy the value of Secret.
Get a Token

curl -X POST \
http://localhost:9090/realms/demo/protocol/openid-connect/token \
-d "grant_type=client_credentials" \
-d "client_id=my-api" \
-d "client_secret=SECRET" \
-H "Content-Type: application/x-www-form-urlencoded"
Response: { "access_token": "...", ... }
Call Your API With the Token

curl -H "Authorization: Bearer ACCESS_TOKEN" http://localhost:8080/api/secure
Token Refresh
Note: No refresh_token is issued with client credentials grant. Request a new access token using the API client credentials each time.

🔑 Getting the RSA Public Key & Verifying JWT Signature
A. From Keycloak Admin Console
Admin Console → Realm Settings → Keys → Find the entry with type RS256.
Click and copy the Public Key (will look like MIIBIj...).
Format as PEM:
-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAv...
-----END PUBLIC KEY-----
Paste into the verification tool.
B. From OIDC JWKS Endpoint
Every realm exposes a JWKs endpoint:
http://localhost:9090/realms/demo/protocol/openid-connect/certs
Copy the entire JWK object (just one of the keys with the matching kid from your JWT header).
C. Using jwt.io
Paste your JWT in the input box.
In “Public Key or Certificate” (right pane):
For PEM: Paste as shown above (with the BEGIN/END lines).
For JWK: Paste the single key object (not the whole array) with kty, kid, n, and e.
D. Common Gotchas
If you get signature failed, re-check PEM formatting (must include BEGIN/END lines).
Copy the public key for the selected realm—the keys are unique per realm and rotate if you restart Keycloak frequently.
Don’t include extra linebreaks or whitespace in the JWT string.


README: Client Credentials - With Roles (@PreAuthorize and Manual)

1. Create Roles in Keycloak
   Go to Realm Roles (e.g., api-reader, api-writer) or Clients → [Your Client] → Roles.
   Add necessary roles.
2. Assign Roles to Service Account
   Go to Clients → [your client, e.g., demo-api] → Service Account Roles.
   Assign role(s) to the service account: e.g., assign the api-reader role.
3. Obtain Access Token (Client Credentials Flow)
   curl -X POST \
   http://localhost:9090/realms/demo/protocol/openid-connect/token \
   -d "grant_type=client_credentials" \
   -d "client_id=demo-api" \
   -d "client_secret=SECRET" \
   -H "Content-Type: application/x-www-form-urlencoded" \
   | jq .
   Copy the access_token value.
4. Inspect JWT for Roles
   Paste your token at jwt.io and look for:

"resource_access": {
"demo-api": {
"roles": ["api-reader"]
}
}
🚀 Spring Boot: Protecting Endpoints
1. Authority-Based Security with @PreAuthorize (Recommended)
   @GetMapping("/role-access-spring")
   @PreAuthorize("hasAuthority('ROLE_api-reader')")
   public String onlyApiReaderRole() {
   return "You have the api-reader role!";
   }
   Note: You must configure a custom JwtAuthenticationConverter so client roles in resource_access become Spring authorities.
   See SecurityConfig.java for a ready-to-use implementation.

2. Manual Client Role Parsing (From JWT Claims)
   @GetMapping("/client-role-endpoint")
   public String onlyClientRole(@AuthenticationPrincipal Jwt jwt) {
   List<String> clientRoles = jwt.getClaim("resource_access") != null ?
   ((Map<String, Map<String, List<String>>>)
   jwt.getClaim("resource_access"))
   .getOrDefault("demo-api", Map.of())
   .getOrDefault("roles", List.of())
   : List.of();
   if (!clientRoles.contains("api-reader")) {
   throw new AccessDeniedException("Missing required client role!");
   }
   return "You are a client role member!";
   }
   🧪 Automated Testing
   src/test/java/com/example/api/RoleDemoControllerTest.java includes:

@Test
void accessGranted_whenApiReaderAuthorityPresent() throws Exception {
mockMvc.perform(get("/api/role-access-spring")
.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_api-reader"))))
.andExpect(status().isOk())
.andExpect(content().string("You have the api-reader role!"));
}

@Test
void granted_whenApiReaderRolePresent() throws Exception {
Jwt jwt = buildJwtWithClientRoles(List.of("api-reader"));
mockMvc.perform(get("/api/client-role-endpoint")
.with(jwt().jwt(jwt)))
.andExpect(status().isOk())
.andExpect(content().string("You are a client role member!"));
}
For authority-based endpoints: Use .authorities(new SimpleGrantedAuthority("ROLE_api-reader"))
For claim-parsing endpoints: Build a mock JWT with resource_access.demo-api.roles = ["api-reader"].
🖥️ Example API Call (with a real token)
curl -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8080/api/role-access-spring
# or
curl -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8080/api/client-role-endpoint
