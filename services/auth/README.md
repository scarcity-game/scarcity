# auth

User accounts and identity for Scarcity: stores users with bcrypt password
hashes and mints the RS256 JWTs that every other service verifies against its
JWKS. API and rules: [AGENTS.md](AGENTS.md).

## Run locally
Needs JDK 25 and Docker. From the repo root:

```bash
docker run -d --name scarcity-pg -p 5432:5432 \
  -e POSTGRES_DB=scarcity -e POSTGRES_USER=scarcity -e POSTGRES_PASSWORD=scarcity \
  postgres:18.6
mvn -ntp -q -pl services/auth -am package -DskipTests
java -jar services/auth/target/scarcity-auth.jar
```

The API is on 8080, actuator (health, Prometheus) on 8081. The defaults, in
`src/main/resources/application.yml`, match that database; Flyway creates the
schema.

Without a signing key the service makes an **ephemeral** one, and tokens stop
verifying after a restart. For a stable key, generate one outside the repo and
never commit it:

```bash
mkdir -p ~/.scarcity
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out ~/.scarcity/auth-private.pem
export AUTH_JWT_PRIVATE_KEY_PATH=~/.scarcity/auth-private.pem
```

The file must be PKCS#8 PEM (`BEGIN PRIVATE KEY`). Convert a PKCS#1 key
(`BEGIN RSA PRIVATE KEY`) with:

```bash
openssl pkcs8 -topk8 -nocrypt -in old.pem -out private.pem
```

To let services such as `orbital` in, point `AUTH_SERVICE_KEYS_DIR` at a
directory with one file per principal, holding its API key.

Get a token:

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"correct horse battery"}'
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"correct horse battery"}'
```

## Test and build the image
From the repo root; the tests need Docker (Testcontainers).

```bash
mvn -ntp -q -pl services/auth -am verify
docker build -f services/auth/Dockerfile -t scarcity-auth .
```
