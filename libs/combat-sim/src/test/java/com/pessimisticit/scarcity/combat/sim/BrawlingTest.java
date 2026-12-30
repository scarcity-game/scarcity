package com.pessimisticit.scarcity.combat.sim;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** What a mob makes of what it carries in a {@link Duel}. */
class BrawlingTest {

    private static final int FIGHTS = 300;

    /** A mob of {@code species} that carries {@code items}, the first of them equipped if it can be, and no kit. */
    private record Carrying(String species, List<Item> items) implements Combatant {

        @Override
        public String name() {
            return species;
        }

        @Override
        public double level() {
            return new Foe(species).level();
        }

        @Override
        public Made make(String id, int firstItem, Controller controller, RandomGenerator rng) {
            Creature bare = (Creature) new Foe(species).make(id, firstItem, controller, rng).entity();
            Gear gear = Gear.of(items, firstItem);
            return new Made(gear.fitted(bare), gear);
        }
    }

    private static Item item(String prototype) {
        return ItemPrototypes.standard().get(prototype);
    }

    /** What an ogre that carries {@code items} and one that strikes with a {@code weapon} make of each other. */
    private static Tally against(String weapon, Item... items) {
        Combatant other = new Carrying("ogre", List.of(item(weapon).withEquipped(true)));
        Duel duel = new Duel(new Matchup(Matchup.Kind.CREATURE, "ogre", null, "ogre",
                new Carrying("ogre", List.of(items)), other, null));
        SplittableRandom rng = new SplittableRandom(1);
        Tally tally = new Tally(FIGHTS);
        IntStream.range(0, FIGHTS).forEach(_ -> tally.add(duel.fight(rng)));
        return tally;
    }

    @Test
    void rocksCostItsFoeSomethingOnTheWay() {
        Item rock = item("rock");
        Item rocks = rock.combine(rock).combine(rock).combine(rock);
        assertThat(against("club", item("club").withEquipped(true), rocks).lost(1))
                .isGreaterThan(1.05 * against("club", item("club").withEquipped(true)).lost(1));
    }

    @Test
    void aPotionOfHealingWinsItMoreFights() {
        Item club = item("club").withEquipped(true);
        assertThat(against("club", club, item("potion-of-healing")).leftWinRate())
                .isGreaterThan(against("club", club).leftWinRate() + 0.05);
    }

    @Test
    void itChangesItsWeaponBetweenBlowsAndNeverStandsThereTrying() {
        Item knife = item("knife").withEquipped(true);
        Item club = item("club");
        assertThat(against("great-club", knife, club).lost(1)).as("a slow foe leaves it the second it takes")
                .isGreaterThan(1.5 * against("great-club", knife).lost(1));
        assertThat(against("knife", knife, club).lost(1)).as("a quick one doesn't, and it strikes on")
                .isGreaterThan(0.9 * against("knife", knife).lost(1));
    }

    @Test
    void onlyMobsThatBrawlerPlaysMayCarryWhatTheyHaveNotEquipped() {
        // A duel has every mob with something spare weigh it as brawler does, which others' services don't.
        for (Species species : Mobs.standard().all().values()) {
            long slots = Kit.of(species.prototype()).stream()
                    .flatMap(piece -> item(piece.item().prototype()).slots().stream()).distinct().count();
            long filled = Kit.of(species.prototype()).stream()
                    .mapToLong(piece -> Math.max(1, item(piece.item().prototype()).slots().size())).sum();
            if (filled > slots) {
                assertThat(species.controller()).as(species.prototype())
                        .isEqualTo(new Controller.Service("brawler"));
            }
        }
    }
}
