# world-engine

Runs one advance of an area in memory: an intent's action, then events and
effects until someone must decide. Pure Java. Rules: [AGENTS.md](AGENTS.md).

    cd libs/world-engine
    mvn -B -f ../../pom.xml -pl libs/world-engine -am verify

No Docker needed.
