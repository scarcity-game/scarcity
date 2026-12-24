# tasks

The scheduled jobs over the world schema. A k8s CronJob (`k8s-resources/tasks`, every 5
minutes) starts the app; it runs every task once and exits, 0 when all of them worked and 1
otherwise. It serves nothing. Rules: [AGENTS.md](AGENTS.md).

- **Game sweep:** idles the games nobody has acted in for 7 days and closes them after 30
  (`tasks.games`).
- **Archiver:** archives games closed for longer than their grace and deletes their areas,
  keeping the game row (`tasks.archive`): 7 days for a game a user played, 1 day for one only
  services played, with 4 minutes of deleting per run.

The defaults are in `src/main/resources/application.yml`.

## Run it locally
On JDK 25, from the repo root, against a local Postgres that world has migrated:

```sh
mvn -q -pl services/tasks -am install -DskipTests
java -jar services/tasks/target/scarcity-tasks.jar
echo "exit $?"
```

## Tests
They need Docker (Testcontainers).

```sh
mvn -B -ntp -q -pl services/tasks -am install -DskipTests
mvn -B -ntp -q -pl services/tasks verify
```
