package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;

/** Every mob class: a blank of each, in the order every draw over them uses. A new mob is one line here. */
public final class SpeciesList {

    private final List<Species> blanks;

    /** Makes a blank of every mob class. */
    public SpeciesList() {
        this.blanks = List.of(new Adder(), new AncientDragon(), new Bandit(), new BanditCaptain(), new Basilisk(),
                new BlackPudding(), new BrownBear(), new CaveBat(), new CaveBear(), new CaveDrake(),
                new CaveSpider(), new Crocodile(), new Crow(), new Cutthroat(), new DireBoar(), new DireWolf(),
                new Eagle(), new FireAnt(), new FireDrake(), new FloatingEye(), new FrostGiant(), new Gazer(),
                new Ghost(), new Ghoul(), new GiantBat(), new GiantBeetle(), new GiantCentipede(),
                new GiantLizard(), new GiantNewt(), new GiantRat(), new GiantScorpion(), new GiantSpider(),
                new GiantWasp(), new Goblin(), new GoblinChief(), new GoblinWarrior(), new GreaterDemon(),
                new GreenSlime(), new GreyOoze(), new HillGiant(), new Imp(), new Jackal(), new Kobold(),
                new KoboldWarrior(), new LesserDemon(), new Lion(), new Lynx(), new Mouse(), new OchreJelly(),
                new Ogre(), new OgreWarlord(), new Orc(), new OrcChieftain(), new OrcWarrior(), new Panther(),
                new Python(), new Razorcap(), new Skeleton(), new SkeletonKnight(), new SkeletonWarrior(),
                new Toadstool(), new Troll(), new Warg(), new Wight(), new WildBoar(), new WildBull(),
                new WildDog(), new Wildcat(), new Wolf(), new Wraith(), new Wyrmling(), new YoungOgre(),
                new Zombie());
    }

    /** A blank of every mob class, in that order. */
    public List<Species> all() {
        return blanks;
    }
}
