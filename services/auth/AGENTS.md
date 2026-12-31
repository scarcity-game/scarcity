# AGENTS.md: services/auth

Owns user accounts and identity: bcrypt password hashes, RS256 JWTs, and the
JWKS every other service verifies them with. Schema `auth`, managed with Flyway.
Claims, service principals and ports: root [`AGENTS.md`](../../AGENTS.md).

## Contract
Other modules depend on this; change it only through the root agent.

| Method | Path | Request | Response |
|---|---|---|---|
| POST | `/api/auth/register` | `{"username","password"}` | `201 {"id","username","createdAt"}`; `409` name taken; `400` invalid |
| POST | `/api/auth/login` | `{"username","password"}` | `200 {"token","tokenType":"Bearer","expiresAt"}`; `401` bad credentials; `400` field missing |
| POST | `/api/auth/refresh` | `{"user": <id>}` and the session's cookie | as login; `401` when the session is over, or isn't that user's |
| POST | `/api/auth/logout` | the session's cookie, no body | `204`; also without a session |
| GET | `/api/auth/me` | `Authorization: Bearer <jwt>` | `200 {"id","username","createdAt"}`; `401` without a valid user token, or if the user is gone |
| POST | `/api/auth/service-token` | `X-Api-Key: <key>`, no body | `200 {"token","expiresIn"}`; the same `401` for a missing and an unknown key |
| GET | `/api/auth/.well-known/jwks.json` | | `200` JWKS, public parameters only |

- Login and refresh also set the session's cookie, and logout clears it ("Sessions").
- Errors are RFC 7807 `application/problem+json`; a validation `400` adds
  `errors: [{"field","message"}]` with every violation.
- While Postgres can't be reached, register, login and `/me` give `503` with
  `Retry-After`; other failures, constraint violations included, stay `500`.
  JWKS and the service-token exchange never touch the database.
- `/actuator/**` is 404 on 8080. Nothing under `/api/auth` exposes actuator.
- **Username:** 3-32 of `[A-Za-z0-9_-]`, stored as entered, unique
  case-insensitively. The check before the insert only saves bcrypt work: the
  unique index is the real guard, and its violation is the `409`.
- **Password:** NFKC-normalised first (`Password.normalized()`, called only from
  `AuthService`), with no trimming or case folding, then 8-128 code points and
  at most 72 UTF-8 bytes. bcrypt ignores what follows byte 72, so longer ones
  are rejected, never truncated.
- **User token:** exactly `iss`, `sub`, `username`, `iat`, `exp`; `kid` is the
  key's RFC 7638 thumbprint. There is no `jti` and `iat` is in whole seconds, so
  logins of one user in the same second return the same token. `/me` allows
  30 s of clock skew.
- **Service token:** `kind=service`, `sub=<principal>`, no `username`, so `/me`
  rejects it.

## Sessions
A user token lives an hour (`auth.jwt.ttl`). A login lasts longer: its **refresh token**,
an opaque random value in the cookie `scarcity_refresh`, gets the next user token.
- **The cookie** is `HttpOnly`, `Secure`, `SameSite=Strict` and for `/api/auth` only,
  with no `Max-Age`. Never put a refresh token in a body, log line or span; the
  database has only its SHA-256.
- **Each renewal swaps it for a new one.** One used again after `auth.session.reuse`
  (1 minute, for a second tab or a lost answer) is a stolen copy: its whole session ends.
- **It ends** 7 days after its last renewal, 30 days after the login, or at logout
  (`auth.session`). A user token already out stays valid until it expires.
- The request names the user its page belongs to: a browser has one cookie, and
  another user may have logged in from another tab.

## Keys
- `AUTH_JWT_PRIVATE_KEY_PATH`: an RSA key of at least 2048 bits (3072 expected)
  as PKCS#8 PEM; the public key is derived from it. PKCS#1 is refused. A set but
  unusable path fails startup; unset, an ephemeral key is made and a warning
  logged (development only).
- The JWKS has one key. Rotation is not designed.
- `AUTH_SERVICE_KEYS_DIR`: one file per principal, named for it
  (`[a-z][a-z0-9-]*`), holding its key (at least 16 characters, no two alike). A
  malformed directory fails startup; unset, every exchange is a `401`. Keys are
  read once, at startup, so a new key needs a restart.

## Rules
- Every login failure is one byte-identical `401`. Each path runs at least one
  bcrypt compare, on a dummy hash for an unknown user. Never add an enumeration
  oracle: not in responses, timing, logs or spans.
- A password that NFKC changes may get a second compare, on its raw form, for
  hashes made before normalisation; a match replaces the hash.
- Never put a username, password, hash, refresh token, API key or key digest in a log line,
  span or metric. Audit lines (`AuditLog`) carry the user id on success only,
  and every login failure logs the same line.
  A service token's line names its `principal`, never as `user`. No log key under `service`: the
  ECS format writes that object itself and drops the whole line.
- No Spring Security starter: `spring-security-crypto` and `nimbus-jose-jwt`
  directly. Boot doesn't manage nimbus, so its version in `pom.xml` follows the
  one `spring-security-oauth2-jose` uses. Data access is `JdbcClient`, no JPA.
- `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` is unset to turn
  export off, never empty: an empty value fails startup.
- Build outgoing HTTP clients from the injected `RestClient.Builder`, never
  `RestClient.create()`, or their calls aren't traced.
- JVM flags go in the Dockerfile's `ENTRYPOINT`, not `JAVA_TOOL_OPTIONS`: the JVM
  echoes that as a line that isn't JSON.
- `EcsLoggingIntegrationTest` has its own surefire execution because Boot
  configures logback once per JVM; don't fold it into the others.

Build and test, from the repo root (needs Docker):
`mvn -ntp -q -pl services/auth -am verify`.
