# codex

The game's content: every species (mob classes with their category classes and
faction interfaces), every item class, the dungeon's branches, and the data files `kits.json`,
`factions.json` and `appearances.json`. `libs/world-model` finds it through
`java.util.ServiceLoader` (`Content`, implemented by `Codex`), so the model never
depends on it; whatever builds entities or reads stored resources adds this module.

See [AGENTS.md](AGENTS.md).

    cd libs/codex
    mvn -B -f ../../pom.xml -pl libs/codex -am verify

No Docker needed.
