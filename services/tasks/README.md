# tasks

The scheduled jobs over the world schema (#578). A k8s CronJob
(`k8s-resources/tasks`, every 5 minutes) starts the app; it runs every task
once and exits, 0 when all of them worked and 1 otherwise. It serves nothing.

Tasks:
- **Game sweep** (#503): idles and closes the games nobody acts in
  (`docs/resources.md`, "Game status"). `tasks.games.idle-after` (7d) and
  `close-after` (30d).
- **Archiver** (#505): archives the games closed for longer than their grace
  and deletes their areas, keeping the game row. `tasks.archive.grace` (7d,
  a game a user played), `unplayed-grace` (1d, one only services played:
  a dive, an orbiter) and `budget` (4m of deleting per run; the next run
  carries on).

## Run it locally
Against a local Postgres that world has migrated:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
mvn -q -pl services/tasks -am install -DskipTests
java -jar services/tasks/target/scarcity-tasks.jar
echo "exit $?"
```

## Tests
```sh
mvn -B -ntp -q -pl services/tasks -am install -DskipTests
mvn -B -ntp -q -pl services/tasks verify
```
`GameSweepTest` and `GameArchiverTest` need Docker (Testcontainers); `TaskRunTest` doesn't.
