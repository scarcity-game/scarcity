package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** What is read off one step of a walk that a whole advance can't be made to show at will. */
class StrideTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String ME = "entity:00000000-0000-4000-8000-000000000001";
    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000002";
    private static final String ORC = "entity:00000000-0000-4000-8000-000000000003";
    private static final Step.Params STEP = new Step.Params(new Position(1.0, 0.0));
    private static final Goal EAST = new Goal.Point(new Position(5.0, 0.0));

    private static Entity me(double x, double hp) {
        return new Player("human", "me").withPosition(new Position(x, 0.0)).withRadius(0.3).withSpeed(1.0)
                .withVision(10.0).withDamageable(true).withHp(hp).withMaxHp(10.0).withId(ME);
    }

    private static Entity mob(String id, double x) {
        return new Mob("goblin", "goblin").withPosition(new Position(x, 3.0)).withRadius(0.2).withDamageable(true)
                .withHp(5.0).withMaxHp(5.0).withId(id);
    }

    private static Walker walker(Entity... entities) {
        return walkerAt(0.0, entities);
    }

    private static Walker walkerAt(double time, Entity... entities) {
        Map<String, Entity> all = new TreeMap<>();
        for (Entity entity : entities) {
            all.put(entity.id(), entity);
        }
        return new Walker(AreaView.of(AREA, new Area("Test", time).withId(AREA), all), ME);
    }

    @Test
    void lessHpOrNoneIsBeingHurtAndMoreIsNot() {
        assertThat(new Stride(walker(me(0.0, 9.0)), walker(me(1.0, 8.9)), STEP).isHurt()).isTrue();
        assertThat(new Stride(walker(me(0.0, 9.0)), walker(), STEP).isHurt()).as("dead").isTrue();
        assertThat(new Stride(walker(me(0.0, 9.0)), walker(me(1.0, 9.1)), STEP).isHurt()).isFalse();
    }

    @Test
    void aBlowHurtsThoughMoreWasRegainedMeanwhile() {
        Entity before = me(0.0, 5.0).withAttributes(new Attributes(1.0, 1.0, 1.0, 1.0)).asOf(0.0);
        Entity rested = before.asOf(50.0);
        assertThat(rested.hp()).isGreaterThan(before.hp() + 0.1);
        Entity struck = ((Creature) rested).struck(rested.hp() - 0.1, 50.0);
        assertThat(new Meanwhile(walker(before), walkerAt(50.0, rested)).isHurt()).isFalse();
        assertThat(new Meanwhile(walker(before), walkerAt(50.0, struck)).isHurt()).isTrue();
    }

    @Test
    void aNewcomerIsTheNearestMobThatWasntInSightButNotTheOneWalkedUpTo() {
        Walker before = walker(me(0.0, 9.0));
        Stride stride = new Stride(before, walker(me(1.0, 9.0), mob(GOBLIN, 1.0), mob(ORC, 5.0)), STEP);
        assertThat(stride.newcomer(EAST)).contains(GOBLIN);
        assertThat(stride.newcomer(new Goal.Creature(GOBLIN, new Distance.Metres(1.0)))).contains(ORC);
        Entity remembered = mob(GOBLIN, 1.0).withRemembered(true);
        assertThat(new Stride(before, walker(me(1.0, 9.0), remembered), STEP).newcomer(EAST)).isEmpty();
    }

    @Test
    void aStepIntoWhatTheWalkerTouchesCantStart() {
        Walker walker = walker(me(0.0, 9.0), mob(GOBLIN, 0.5).withPosition(new Position(0.5, 0.0)));
        assertThat(walker.stepToward(new Position(5.0, 0.0), null)).isEmpty();
        assertThat(walker.stepToward(new Position(-5.0, 0.0), null))
                .contains(new Step.Params(new Position(-1.0, 0.0)));
    }

    @Test
    void aStepStillUnderWaySaysNothingYet() {
        Entity busy = me(0.0, 9.0).withAction(new ActionInProgress("step", WorldJson.MODEL.toObject(STEP), 0.0, 1.0,
                Timing.CHANNEL, 1L));
        assertThat(new Stride(walker(me(0.0, 9.0)), walker(busy), STEP).end(EAST)).isEmpty();
    }
}
