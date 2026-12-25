package com.pessimisticit.scarcity.predator;

import static com.pessimisticit.scarcity.predator.Den.MATE;
import static com.pessimisticit.scarcity.predator.Den.SELF;
import static com.pessimisticit.scarcity.predator.Den.beast;
import static com.pessimisticit.scarcity.predator.Den.hero;
import static com.pessimisticit.scarcity.predator.Den.hunter;
import static com.pessimisticit.scarcity.predator.Den.to;
import static com.pessimisticit.scarcity.predator.Den.turn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.ClearStep;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A wolf that touches others: a step into one is refused by world, and one that is planned again just the same would hold
 * up the area for ever.
 */
class CrowdTest {

    private static final Catalogue RULES = Combat.standard();
    private static final int CROWDS = 300;
    private static final int WOLVES = 6;
    private static final double WOLF = beast("wolf", SELF, new Position(1.0, 1.0), 1.0).radius();
    /** The gap between a wolf and what it stands beside. */
    private static final double BESIDE = 0.05;

    /** It has seen a foe just now, so it doesn't yell. */
    private static final Memory ALARMED = Memory.NONE.withMind(new Mind(Mind.Mode.HUNT, 0.0, null, null).alarmedAt(0.5));

    /** What makes a wolf step. Each takes where the crowd is and gives the wolf's turn. */
    enum Reason {
        CHASE(at -> new Scene(1.0, ALARMED, hero(at))),
        SEARCH(at -> new Scene(1.0, new Memory(List.of(new LastSeen(Den.HERO, at, 0.5)), ALARMED.mind()))),
        ROAM(at -> new Scene(1.0, ALARMED)),
        FLIGHT(at -> new Scene(0.05, ALARMED, hero(at))),
        STAIRS(at -> new Scene(1.0, ALARMED, Stairs.down("stairs").withTo(MATE, "area:00000000-0000-4000-8000-000000000009")
                .withTaken(new Stairs.Taken(Den.HERO, "player", 0.5)).withPosition(at)
                .withId("entity:00000000-0000-4000-8000-0000000000e4").withVersion(1)));

        private final Function<Position, Scene> scene;

        Reason(Function<Position, Scene> scene) {
            this.scene = scene;
        }
    }

    /** The wolf's share of its hp, what it remembers, and who else is there but the crowd. */
    private record Scene(double share, Memory memory, Entity... others) {
    }

    /** Wolves shoulder to shoulder in a ring round {@code at}. */
    private static List<Entity> ring(Position at, double turned) {
        double radius = 0.3 + WOLF + BESIDE;
        List<Entity> ring = new ArrayList<>();
        for (int k = 0; k < WOLVES; k++) {
            ring.add(beast("wolf", MATE.replaceAll("e2$", "f" + k),
                    ClearStep.along(at, turned + k * 2 * Math.asin(WOLF / radius), radius), 1.0));
        }
        return ring;
    }

    @ParameterizedTest
    @EnumSource(Reason.class)
    void whateverMakesItStepWorldAcceptsTheStep(Reason reason) {
        SplittableRandom where = new SplittableRandom(3);
        for (int i = 0; i < CROWDS; i++) {
            Position at = new Position(where.nextDouble(1.0, 3.0), where.nextDouble(1.0, 9.0));
            Scene scene = reason.scene.apply(at);
            List<Entity> others = ring(at, where.nextDouble(Math.TAU));
            // It touches one of them.
            Position touching = others.get(where.nextInt(WOLVES)).position();
            Entity wolf = beast("wolf", SELF, ClearStep.along(touching, where.nextDouble(Math.TAU), 2 * WOLF), scene.share());
            others.addAll(List.of(scene.others()));
            Situation turn = turn(wolf, 1.0, scene.memory(), others.toArray(Entity[]::new));
            Plan plan = hunter(i).plan(turn);
            assertThatCode(() -> RULES.start(plan.actionSpec(), new Actor(SELF, wolf, turn.areaView())))
                    .as(reason + " " + i).doesNotThrowAnyException();
        }
    }

    @Test
    void oneShutOutByOthersWaitsAndGoesOnOnceTheWayIsFree() {
        // The ring is shut, and it touches the wolf between it and the hero.
        Position at = new Position(2.0, 5.0);
        Entity wolf = beast("wolf", SELF, new Position(2.0, 5.0 - 0.3 - 3 * WOLF - BESIDE), 0.9);
        List<Entity> crowd = ring(at, -Math.PI / 2);
        crowd.add(hero(at));
        Plan shutOut = hunter(1).plan(turn(wolf, 1.0, ALARMED, crowd.toArray(Entity[]::new)));
        assertThat(shutOut.actionSpec().type()).isEqualTo("wait");

        // The one before it goes away.
        crowd.removeFirst();
        Plan free = hunter(1).plan(turn(wolf, 2.0, Memory.NONE.withMind(shutOut.mind()), crowd.toArray(Entity[]::new)));
        assertThat(to(free).distanceTo(at)).isLessThan(wolf.position().distanceTo(at));
    }
}
