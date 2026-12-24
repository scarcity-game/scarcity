# world-model

Typed game resources, their JSON mapping, and the actions and effects with their
catalogue. Pure Java. Rules: [AGENTS.md](AGENTS.md).

    cd libs/world-model
    mvn -B -f ../../pom.xml -pl libs/world-model -am verify

Tests that need game content are in `libs/codex`. No Docker needed.
