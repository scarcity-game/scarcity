package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.codex.mob.MainDungeon;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import java.util.List;

/** The dungeon's branches: the main one, its wings and its crafted floors. A new one is one line here. */
public final class BranchList {

    private final List<DungeonBranch> branches;

    /** All of them. */
    public BranchList() {
        this.branches = List.of(new MainDungeon(), new OrcBarracks(), new Graveyard(), new BeastCave(),
                new FiendPit(), new Swamp(), new Fortress(), new Mine(), new University(), new MushroomStash(),
                new Forest(), new Tomb(), new HotSpring(), new Castle(), new MagmaChamber(),
                new Restlessness(), new Torment(), new GladiatorsTomb(), new TrashPit());
    }

    /** All of them, in the order a game's draws pick from. */
    public List<DungeonBranch> all() {
        return branches;
    }
}
