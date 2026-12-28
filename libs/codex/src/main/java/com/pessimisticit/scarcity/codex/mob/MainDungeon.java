package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.codex.item.MainDungeonFinds;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Find;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The main dungeon: every mob there is, the ones a dungeon is known for the commonest, and the items of
 * {@link MainDungeonFinds}.
 */
public final class MainDungeon implements DungeonBranch {

    private static final Map<Rarity, List<String>> MOBS = Map.of(
            Rarity.COMMON, List.of(
                    GiantRat.PROTOTYPE, CaveBat.PROTOTYPE, Jackal.PROTOTYPE, GiantNewt.PROTOTYPE,
                    Kobold.PROTOTYPE, Adder.PROTOTYPE, CaveSpider.PROTOTYPE, Skeleton.PROTOTYPE,
                    Goblin.PROTOTYPE, Zombie.PROTOTYPE, KoboldWarrior.PROTOTYPE, GiantCentipede.PROTOTYPE,
                    GiantBeetle.PROTOTYPE, GiantLizard.PROTOTYPE, Wolf.PROTOTYPE, GiantBat.PROTOTYPE,
                    GoblinWarrior.PROTOTYPE, GiantSpider.PROTOTYPE, Orc.PROTOTYPE, Warg.PROTOTYPE,
                    Ogre.PROTOTYPE, Python.PROTOTYPE, GiantScorpion.PROTOTYPE, OrcWarrior.PROTOTYPE,
                    GoblinChief.PROTOTYPE, Crocodile.PROTOTYPE, CaveDrake.PROTOTYPE, OrcChieftain.PROTOTYPE,
                    Troll.PROTOTYPE, OgreWarlord.PROTOTYPE, CaveBear.PROTOTYPE, HillGiant.PROTOTYPE),
            Rarity.UNCOMMON, List.of(
                    FireAnt.PROTOTYPE, Mouse.PROTOTYPE, GiantWasp.PROTOTYPE, Toadstool.PROTOTYPE,
                    FloatingEye.PROTOTYPE, GreenSlime.PROTOTYPE, WildDog.PROTOTYPE, Cutthroat.PROTOTYPE,
                    Razorcap.PROTOTYPE, Wyrmling.PROTOTYPE, YoungOgre.PROTOTYPE, GreyOoze.PROTOTYPE,
                    SkeletonWarrior.PROTOTYPE, Bandit.PROTOTYPE, Ghoul.PROTOTYPE, DireBoar.PROTOTYPE,
                    DireWolf.PROTOTYPE, LesserDemon.PROTOTYPE, OchreJelly.PROTOTYPE, SkeletonKnight.PROTOTYPE,
                    Wraith.PROTOTYPE, BanditCaptain.PROTOTYPE, Gazer.PROTOTYPE, Basilisk.PROTOTYPE,
                    Wight.PROTOTYPE, BlackPudding.PROTOTYPE, FireDrake.PROTOTYPE, FrostGiant.PROTOTYPE),
            Rarity.RARE, List.of(
                    Crow.PROTOTYPE, Wildcat.PROTOTYPE, Ghost.PROTOTYPE, Imp.PROTOTYPE, WildBoar.PROTOTYPE,
                    Eagle.PROTOTYPE, Lynx.PROTOTYPE, Panther.PROTOTYPE, WildBull.PROTOTYPE,
                    BrownBear.PROTOTYPE, Lion.PROTOTYPE, GreaterDemon.PROTOTYPE, AncientDragon.PROTOTYPE));

    @Override
    public String name() {
        return SpawnTable.DUNGEON;
    }

    @Override
    public int minStairsDown() {
        return 2;
    }

    @Override
    public int maxStairsDown() {
        return 5;
    }

    /** The first floor and the last. */
    @Override
    public Set<Integer> extraLargeDepths() {
        return Set.of(0, 16);
    }

    @Override
    public double squareMetresPerMob() {
        return 190.0;
    }

    @Override
    public double minFloorArea() {
        return 150.0;
    }

    @Override
    public Map<Rarity, List<String>> mobs() {
        return MOBS;
    }

    @Override
    public double squareMetresPerFind() {
        return 300.0;
    }

    @Override
    public Map<Rarity, List<Find>> finds() {
        return MainDungeonFinds.FINDS;
    }
}
