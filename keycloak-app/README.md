# Keycloak Demo API - Password Grant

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

### 5. Testing

#### 1. Public Endpoint

- Can be invoked without JWT Token

```
curl -X GET http://localhost:8080/api/public
```

#### 2. Generate JWT Token
- User: `test-user`

```
curl -k -X POST http://localhost:9090/realms/demo-realm/protocol/openid-connect/token \
    --data-urlencode "grant_type=password" \
    --data-urlencode "client_id=demo-api" \
    --data-urlencode "client_secret=<client-secret>" \
    --data-urlencode "username=test-user" \
    --data-urlencode "password=<password>"

```
> **NOTE:**  
> 1. Replace `<client-secret>` (see Keycloak client "Credentials" tab).
> 2. Replace `<password>` with password for `test-user`
> 3. The `access_token` field is the response is your JWT

#### 3. Protected Endpoint

```
export TOKEN=<access_token>
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/protected
Inspect token: Copy/paste into jwt.io
```

#### 4. JWT Validation

- Visit [jwt.io](https://www.jwt.io/) and copy and paste the `<access_token>`. Inspect the decoded token.
- JWT Signature Validation - Get RSA Public Key  
  - Navigate to `Realm Settings → Keys → Find the entry with type RS256` in keycloak `Admin Console`
  - Format as PEM by using the below template and paste into the verification tool.
      
```
PEM Template

----BEGIN PUBLIC KEY-----
<paste public key>
-----END PUBLIC KEY----- 
```