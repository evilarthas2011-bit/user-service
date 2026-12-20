# user-service

User profile and payment card service of the JAC platform (port **8081**).
Java 21, Spring Boot 3.4.1, PostgreSQL, Liquibase, Redis cache, Spring Security
(OAuth2 Resource Server / JWKS).

## REST API

### Users — `/api/v1/users`

| Method | Path | Access |
| --- | --- | --- |
| `POST` | `/api/v1/users` | ADMIN |
| `GET` | `/api/v1/users` | ADMIN (filters: `name`, `surname`, `active`, `birthDateFrom`, `birthDateTo`, pagination) |
| `GET` | `/api/v1/users/{id}` | owner or ADMIN |
| `GET` | `/api/v1/users/by-email?email=` | owner (JWT `login` equals email) or ADMIN; used by order-service |
| `PUT` | `/api/v1/users/{id}` | owner or ADMIN |
| `PATCH` | `/api/v1/users/{id}/activate` | ADMIN |
| `PATCH` | `/api/v1/users/{id}/deactivate` | ADMIN |
| `DELETE` | `/api/v1/users/{id}` | ADMIN |

### Payment cards — `/api/v1/cards`

| Method | Path | Access |
| --- | --- | --- |
| `POST` | `/api/v1/cards/users/{userId}/cards` | owner or ADMIN |
| `GET` | `/api/v1/cards/users/{userId}/cards` | owner or ADMIN |
| `GET` | `/api/v1/cards/{id}` | card owner or ADMIN |
| `GET` | `/api/v1/cards` | ADMIN (filters: `name`, `surname`, `active`, pagination) |
| `PUT` | `/api/v1/cards/{id}` | card owner or ADMIN |
| `PATCH` | `/api/v1/cards/{id}/activate` | card owner or ADMIN |
| `PATCH` | `/api/v1/cards/{id}/deactivate` | card owner or ADMIN |
| `DELETE` | `/api/v1/cards/{id}` | card owner or ADMIN |

A user can have at most 5 cards.

## Security

- `JwtTokenValidator` validates RS256 tokens locally using the Auth Service JWKS
  endpoint (`JWK_SET_URI`). `JWT_SECRET` is only a legacy HMAC fallback used
  when `JWK_SET_URI` is empty. Refresh tokens are rejected.
- `JwtAuthenticationFilter` builds an `AuthenticatedUser(userId = sub, login, role)`.
- `AccessGuard` enforces ownership: `ADMIN` has access to everything, `USER`
  only to resources whose owner id equals the JWT `sub` (or own email for
  `/by-email`). Ownership violations return `403`, missing resources `404`.

## Cache

`getByIdAsResponse` caches `UserResponse` in the Redis cache `users` (key = id,
TTL 10m). Profile updates/deletions and every card mutation
(create/update/activate/deactivate/delete) evict the affected cache entries so
cached card lists are not stale.

## Configuration

| Variable | Default (local) | Description |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5440/user_service_db` | PostgreSQL JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | Database credentials |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis |
| `JWK_SET_URI` | `http://localhost:8082/.well-known/jwks.json` | Auth Service JWKS endpoint (docker compose default: `http://host.docker.internal:8082/.well-known/jwks.json`) |
| `JWT_ISSUER` | empty | Optional expected `iss` claim |
| `JWT_SECRET` | empty | Legacy HMAC fallback only when `JWK_SET_URI` is empty |

## Run

```bash
./mvnw spring-boot:run     # local profile; needs PostgreSQL 5440 + Redis 6379
./mvnw test                # unit, controller and MockMvc tests; DB tests use Testcontainers and are skipped when Docker is unavailable
docker compose up --build  # user-service-db + redis-cache + user-service
```
