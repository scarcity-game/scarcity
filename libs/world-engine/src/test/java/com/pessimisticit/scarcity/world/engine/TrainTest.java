package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.Train;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** An instant action through the engine: {@code train} takes no time and doesn't cost the turn. */
class TrainTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    private static final String WAITING = "entity:00000000-0000-4000-8000-000000000002";
    private static final String TRAINEE = "entity:00000000-0000-4000-8000-000000000003";
    private static final Controller PLAYER = new Controller.User("user-1");
    private static final Controller OTHER = new Controller.Service("orbital");

    private static Entity trainee() {
        return Prototypes.standard().get("goblin").withPosition(new Position(0.0, 0.0))
                .withSkills(Map.of("swords", 1.0))
                .withSkillPoints(2).withActions(List.of("train", "wait")).withController(PLAYER)
                .withId(TRAINEE).withVersion(1);
    }

    private static Entity waiting() {
        return new Npc("onlooker", "onlooker").withPosition(new Position(9.0, 9.0)).withMass(70_000.0).withRadius(0.3)
                .withActions(List.of("wait")).withController(OTHER).withId(WAITING).withVersion(1);
    }

    @Test
    void trainingTakesNoTimeAndKeepsTheTurnFromOneThatIsPending() {
        Turn turn = new Turn(TRAINEE, PLAYER, 3.0);
        Turn pending = new Turn(WAITING, OTHER, 4.0);
        Area area = new Area("arena", 5.0, 0, turn, List.of(pending)).withId(AREA).withVersion(1);

        AdvanceResult result = new Engine(Combat.standard()).advance(
                AreaSnapshot.of(area, List.of(trainee(), waiting())),
                Intent.of(TRAINEE, Train.specFor("swords", 1), PLAYER), new ScriptedRandom(), 1);

        Entity after = (Entity) result.write(TRAINEE).orElseThrow().resource();
        assertThat(after.skill("swords")).isEqualTo(2.0);
        assertThat(after.skillPoints()).isEqualTo(1);
        assertThat(after.idle()).isTrue();
        assertThat(result.area().time()).isEqualTo(5.0);
        assertThat(result.area().queue()).containsExactly(turn, pending);
    }
}
