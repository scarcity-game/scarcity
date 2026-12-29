package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.codex.item.MainDungeonFinds;
import com.pessimisticit.scarcity.codex.item.Quintessence;
import com.pessimisticit.scarcity.world.model.Scenery;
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
                    Troll.PROTOTYPE, OgreWarlord.PROTOTYPE, CaveBear.PROTOTYPE, HillGiant.PROTOTYPE,
                    StoneBasilisk.PROTOTYPE, GraveLord.PROTOTYPE, TrollKing.PROTOTYPE, StormDrake.PROTOTYPE,
                    FireGiant.PROTOTYPE, BoneTyrant.PROTOTYPE, StormGiant.PROTOTYPE, GreatSerpent.PROTOTYPE,
                    DeathKnight.PROTOTYPE),
            Rarity.UNCOMMON, List.of(
                    FireAnt.PROTOTYPE, Mouse.PROTOTYPE, GiantWasp.PROTOTYPE, Toadstool.PROTOTYPE,
                    FloatingEye.PROTOTYPE, GreenSlime.PROTOTYPE, WildDog.PROTOTYPE, Cutthroat.PROTOTYPE,
                    Razorcap.PROTOTYPE, Wyrmling.PROTOTYPE, YoungOgre.PROTOTYPE, GreyOoze.PROTOTYPE,
                    SkeletonWarrior.PROTOTYPE, Bandit.PROTOTYPE, Ghoul.PROTOTYPE, DireBoar.PROTOTYPE,
                    DireWolf.PROTOTYPE, LesserDemon.PROTOTYPE, OchreJelly.PROTOTYPE, SkeletonKnight.PROTOTYPE,
                    Wraith.PROTOTYPE, BanditCaptain.PROTOTYPE, Gazer.PROTOTYPE, Basilisk.PROTOTYPE,
                    Wight.PROTOTYPE, BlackPudding.PROTOTYPE, FireDrake.PROTOTYPE, FrostGiant.PROTOTYPE,
                    ElderGazer.PROTOTYPE, BroodQueen.PROTOTYPE, DreadWraith.PROTOTYPE, NightPanther.PROTOTYPE,
                    PitFiend.PROTOTYPE, DemonLord.PROTOTYPE, Hellhound.PROTOTYPE, Warlord.PROTOTYPE,
                    PrimalBear.PROTOTYPE, AbyssalOoze.PROTOTYPE, SoulReaper.PROTOTYPE, DireCentipede.PROTOTYPE,
                    TyrantGazer.PROTOTYPE, MountainGiant.PROTOTYPE),
            Rarity.RARE, List.of(
                    Crow.PROTOTYPE, Wildcat.PROTOTYPE, Ghost.PROTOTYPE, Imp.PROTOTYPE, WildBoar.PROTOTYPE,
                    Eagle.PROTOTYPE, Lynx.PROTOTYPE, Panther.PROTOTYPE, WildBull.PROTOTYPE,
                    BrownBear.PROTOTYPE, Lion.PROTOTYPE, GreaterDemon.PROTOTYPE, AncientDragon.PROTOTYPE,
                    ElderWyrm.PROTOTYPE, FrostWyrm.PROTOTYPE, Archdemon.PROTOTYPE));

    /**
     * The level each floor from 0 to 16 is meant for (#1642): what a character is expected to be on reaching it, after
     * the wings on floor 8 for the floors below that, and those on floor 12 for the last.
     */
    private static final List<Double> MOB_LEVELS = List.of(0.8, 2.0, 4.5, 7.0, 8.5, 10.0, 12.5, 15.0, 17.0, 22.0, 24.5,
            27.0, 28.5, 30.0, 32.5, 35.0, 40.0);

    /** The depth of its last floor. */
    private static final int BOTTOM = 16;

    /** How much higher each floor below those is meant for than the one above it. */
    private static final double DEEPER = 4.0;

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
        return Set.of(0, BOTTOM);
    }

    @Override
    public boolean isBottom(int depth) {
        return depth >= BOTTOM;
    }

    @Override
    public Map<Integer, Integer> wingEntrances() {
        return Map.of(4, 2, 8, 2, 12, 2);
    }

    /** One each (#1642). */
    @Override
    public List<Integer> craftedDepths() {
        return List.of(4, 5, 6, 7);
    }

    /** The floors before the first wings (#1642). */
    @Override
    public List<Integer> promisedDepths() {
        return List.of(1, 2, 3);
    }

    @Override
    public String prize() {
        return Quintessence.PROTOTYPE;
    }

    @Override
    public double mobLevel(int depth) {
        int last = MOB_LEVELS.size() - 1;
        return depth <= last ? MOB_LEVELS.get(depth) : MOB_LEVELS.getLast() + DEEPER * (depth - last);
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
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.WALL_LAMP, Scenery.LICHEN),
                Rarity.UNCOMMON, List.of(Scenery.STATUE));
    }

    @Override
    public Map<Rarity, List<Find>> finds() {
        return MainDungeonFinds.FINDS;
    }
}
