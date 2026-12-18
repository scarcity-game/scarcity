package com.pessimisticit.scarcity.world.model.mob;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Every mob class's prototype, by prototype name: the mobs that are classes, not JSON ({@link Species}). */
public final class Mobs {

    private static final Map<String, Species> PROTOTYPES = load();

    private Mobs() {
    }

    /** The prototype {@code name} when a mob class has it; empty otherwise. */
    public static Optional<Species> prototype(String name) {
        return Optional.ofNullable(PROTOTYPES.get(name));
    }

    /** Every mob class's prototype, by name. */
    public static Map<String, Species> all() {
        return PROTOTYPES;
    }

    private static Map<String, Species> load() {
        Map<String, Species> byName = new LinkedHashMap<>();
        Stream.of(Adder.defaults(), AncientDragon.defaults(), Bandit.defaults(), BanditCaptain.defaults(),
                Basilisk.defaults(), BlackPudding.defaults(), BrownBear.defaults(), CaveBat.defaults(),
                CaveBear.defaults(), CaveDrake.defaults(), CaveSpider.defaults(), Crocodile.defaults(),
                Crow.defaults(), Cutthroat.defaults(), DireBoar.defaults(), DireWolf.defaults(),
                Eagle.defaults(), FireAnt.defaults(), FireDrake.defaults(), FloatingEye.defaults(),
                FrostGiant.defaults(), Gazer.defaults(), Ghost.defaults(), Ghoul.defaults(),
                GiantBat.defaults(), GiantBeetle.defaults(), GiantCentipede.defaults(), GiantLizard.defaults(),
                GiantNewt.defaults(), GiantRat.defaults(), GiantScorpion.defaults(), GiantSpider.defaults(),
                GiantWasp.defaults(), Goblin.defaults(), GoblinChief.defaults(), GoblinWarrior.defaults(),
                GreaterDemon.defaults(), GreenSlime.defaults(), GreyOoze.defaults(), HillGiant.defaults(),
                Imp.defaults(), Jackal.defaults(), Kobold.defaults(), KoboldWarrior.defaults(),
                LesserDemon.defaults(), Lion.defaults(), Lynx.defaults(), Mouse.defaults(),
                OchreJelly.defaults(), Ogre.defaults(), OgreWarlord.defaults(), Orc.defaults(),
                OrcChieftain.defaults(), OrcWarrior.defaults(), Panther.defaults(), Python.defaults(),
                Razorcap.defaults(), Skeleton.defaults(), SkeletonKnight.defaults(),
                SkeletonWarrior.defaults(), Toadstool.defaults(), Troll.defaults(), Warg.defaults(),
                Wight.defaults(), WildBoar.defaults(), WildBull.defaults(), WildDog.defaults(),
                Wildcat.defaults(), Wolf.defaults(), Wraith.defaults(), Wyrmling.defaults(),
                YoungOgre.defaults(), Zombie.defaults())
                .forEach(species -> {
                    if (byName.putIfAbsent(species.prototype(), species) != null) {
                        throw new IllegalStateException("two mob classes are " + species.prototype());
                    }
                });
        return Collections.unmodifiableMap(byName);
    }
}
