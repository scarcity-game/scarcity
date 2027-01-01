# chat

Player chat (OOC): one room per game. API: [`docs/chat.md`](../../docs/chat.md).

Settings are `scarcity.chat.*` in `src/main/resources/application.yml`.

Build and test from this directory (needs Docker): `mvn -B -f ../../pom.xml -pl services/chat -am verify`.
To run it, start a Postgres, `auth` as in [`services/auth`](../auth/README.md) and
[`world`](../world/README.md), then, with them on other ports, `AUTH_JWKS_URI` and `WORLD_URL` pointing at them.
