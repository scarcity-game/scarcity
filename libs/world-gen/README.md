# world-gen

Generates area layouts: a tessellation into cells, and which of them are floor,
with walls, stairs and spawn points. Pure Java. Rules: [AGENTS.md](AGENTS.md).

    cd libs/world-gen
    mvn -B -f ../../pom.xml -pl libs/world-gen -am verify

No Docker needed.
