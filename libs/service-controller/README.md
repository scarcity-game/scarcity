# service-controller

The shared half of a service that plays entities: it is told a turn, draws a choice
and answers with an intent. Rules: [AGENTS.md](AGENTS.md).

    cd libs/service-controller
    mvn -B -f ../../pom.xml -pl libs/service-controller -am verify

No Docker needed.
