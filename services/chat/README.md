# chat

Player chat (OOC): one room for every signed-in user. API: [`docs/chat.md`](../../docs/chat.md).

Settings are `scarcity.chat.*` in `src/main/resources/application.yml`. `CHAT_ADMINS` is a comma-separated list
of the usernames who may delete messages.

Build and test from this directory (needs Docker): `mvn -B -f ../../pom.xml -pl services/chat -am verify`.
To run it, start a Postgres and `auth` as in [`services/auth`](../auth/README.md), then, with `auth` on another
port, `AUTH_JWKS_URI` pointing at it.
