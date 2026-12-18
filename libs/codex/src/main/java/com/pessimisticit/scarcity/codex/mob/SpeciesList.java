package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;
import java.util.stream.Stream;

/** Every mob class: a blank of each, in the order every draw over them uses. A new mob is one line here. */
public final class SpeciesList {

    private SpeciesList() {
    }

    /** A blank of every mob class, made afresh. */
    public static List<Species> all() {
        return Stream.of(Adder.defaults(), AncientDragon.defaults(), Bandit.defaults(), BanditCaptain.defaults(),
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
                .toList();
    }
}
