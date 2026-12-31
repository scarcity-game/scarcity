package com.pessimisticit.scarcity.behaviour;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** What a mob at the origin does with a stash some way east of it. */
class GrabTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String SELF = "entity:00000000-0000-4000-8000-000000000021";
    private static final String STASH = "entity:00000000-0000-4000-8000-000000000022";
    private static final String ITEM = "item:00000000-0000-4000-8000-000000000023";
    private static final String PRIZE = "quintessence-of-scarcity";

    private final Intelligence intelligence;

    GrabTest() {
        Behaviours can = new TestBehaviours("behaviours.step.max-distance=2", "behaviours.pause.duration=1",
                "controller.principal=test", "controller.weights.step=1").drawing(new SplittableRandom(1));
        this.intelligence = new Intelligence(can.takePrize(), can.pause());
    }

    private static Creature mob() {
        return (Creature) Prototypes.standard().get("goblin").withPosition(new Position(0.0, 0.0)).withId(SELF)
                .withVersion(1);
    }

    private static Situation turn(Entity self, String item, double away) {
        Item held = new ItemTemplate(item).of(444.0);
        Entity stash = Stash.at(new Position(away, 0.0)).holding(Map.of(ITEM, held)).withId(STASH).withVersion(1);
        return new Situation(new TurnFrame(AREA, SELF, 1, 10.0), self,
                AreaView.of(AREA, new Area(AREA, 10.0), Map.of(SELF, self, STASH, stash)));
    }

    /** The type of what it does, with something else to do each time. */
    private String does(Situation turn) {
        return only(turn).actionSpec().type();
    }

    private Plan only(Situation turn) {
        List<Plan> plans = intelligence.options(turn);
        assertThat(plans).hasSize(1);
        return plans.getFirst();
    }

    @Test
    void itGoesThereAndPicksThePrizeUpAndDoesNothingElse() {
        Situation far = turn(mob(), PRIZE, 6.0);
        assertThat(does(far)).isEqualTo("step");
        Position to = WorldJson.MODEL.fromJson(only(far).actionSpec().params(), Step.Params.class).to();
        assertThat(to.x()).isPositive();
        Situation near = turn(mob(), PRIZE, 0.9);
        assertThat(does(near)).isEqualTo("pick-up");
        assertThat(only(near).actionSpec()).isEqualTo(PickUp.spec(ITEM));
    }

    @Test
    void itMindsItsOwnBusinessWithOneAlreadyWithNoHandsForItOrOverAnythingElse() {
        assertThat(does(turn(mob().withMight(4.0), PRIZE, 0.9))).isEqualTo("wait");
        assertThat(does(turn(mob().withActions(List.of("step", "wait")), PRIZE, 0.9))).isEqualTo("wait");
        assertThat(does(turn(mob(), "amulet", 0.9))).isEqualTo("wait");
    }
}
