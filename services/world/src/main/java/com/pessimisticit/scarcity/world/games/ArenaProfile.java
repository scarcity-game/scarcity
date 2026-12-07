package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.seed.ArenaGame;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** The {@code arena} profile (#449, #455): one room of dens whose mobs fight, the user watching. */
@Component
class ArenaProfile implements GameProfile {

    /** A mob an arena may use, as the form shows it. */
    record Mob(String prototype, String name, String faction) {
    }

    /** Its options: which mobs, and at most how many dens of each. */
    record Options(List<Mob> mobs, int maxDensPerMob) {
    }

    private final Games games;

    ArenaProfile(Games games) {
        this.games = games;
    }

    @Override
    public String name() {
        return ArenaGame.PROFILE;
    }

    @Override
    public Options options() {
        List<Mob> mobs = ArenaGame.MOBS.stream().map(prototypeName -> {
            Entity prototype = Prototypes.get(prototypeName);
            return new Mob(prototypeName, prototype.name(), prototype.faction());
        }).toList();
        return new Options(mobs, ArenaGame.MAX_DENS_PER_MOB);
    }

    @Override
    public Games.Made make(JsonNode options, Owner owner) {
        return games.arena(WorldJson.fromJson(options, ArenaGame.Options.class, "options"), owner);
    }
}
