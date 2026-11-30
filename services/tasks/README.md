# tasks

The scheduled jobs over the world schema (#578). A k8s CronJob
(`k8s-resources/tasks`, every 5 minutes) starts the app; it runs every task
once and exits, 0 when all of them worked and 1 otherwise. It serves nothing.

Tasks:
- **Game sweep** (#503): idles and closes the games nobody acts in
  (`docs/resources.md`, "Game status"). `tasks.games.idle-after` (7d) and
  `close-after` (30d).

Next: the archiver (#505).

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
`GameSweepTest` needs Docker (Testcontainers); `TaskRunTest` doesn't.
