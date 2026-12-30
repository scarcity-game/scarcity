package com.pessimisticit.scarcity.brawler;

import static com.pessimisticit.scarcity.brawler.ChoicesTest.AREA;
import static com.pessimisticit.scarcity.brawler.ChoicesTest.KIN;
import static com.pessimisticit.scarcity.brawler.ChoicesTest.SELF;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Chooser;
import com.pessimisticit.scarcity.controller.Planner;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * A goblin in a room 5 by 11 m whose only way out, a corridor 1 m wide from its middle, another goblin plugs. The hero
 * stands in the corridor beyond that one. Each turn is told as world tells it: what the goblin perceives, and its
 * memory.
 */
class WithdrawalTest {

    private static final Map<String, Cell> CELLS = cells();
    private static final Position MOUTH = new Position(4.3, 5.5);
    private static final Entity FOE = ChoicesTest.hero(8.5, 5.5)
            .withAttributes(new Attributes(1.0, 4.0, 4.0, 4.0));
    private static final Entity PLUG = ChoicesTest.goblin(KIN, 6.0, 5.5);

    /** The goblin, moved on turn after turn, each a second long. */
    private static final class Stand {

        private final Planner planner;
        private Entity self;
        private List<Item> items;
        private Memory memory;
        private double time;

        Stand(Chooser chooser) {
            this.planner = new Planner(chooser, 1.0);
            this.self = ChoicesTest.goblin(SELF, MOUTH.x(), MOUTH.y());
            this.items = List.of();
            this.memory = Memory.NONE;
            this.time = 100.0;
        }

        /** Its next turn, among {@code others}, played: what it did. */
        ActionSpec turn(Entity... others) {
            Situation situation = situation(others);
            TurnAnswer answer = planner.decide(situation).answer();
            memory = answer.mind() == null ? situation.memory() : situation.memory().withMind(answer.mind());
            if (answer.actionSpec().type().equals("step")) {
                self = self.withPosition(WorldJson.MODEL.fromJson(answer.actionSpec().params(), Step.Params.class)
                        .to());
            }
            time += 1.0;
            return answer.actionSpec();
        }

        /** What of {@code others} it is told of, and what it remembers then. */
        private Situation situation(Entity... others) {
            Map<String, Entity> told = new TreeMap<>();
            List<Shape.Polygon> walls = new ArrayList<>();
            CELLS.values().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).forEach(cell -> {
                String id = cell.id().replace("cell:", "entity:");
                told.put(id, Materials.standard().get("granite").wall(cell).withId(id));
                walls.add(new Shape.Polygon(cell.polygon()));
            });
            Sight sight = new Sight(self, 8.0, walls);
            List<Entity> foes = new ArrayList<>();
            for (Entity other : others) {
                if (sight.perceives(other)) {
                    told.put(other.id(), other);
                    if (Factions.standard().hostile(self, other)) {
                        foes.add(other);
                    }
                }
            }
            told.put(self.id(), self);
            return new Situation(new TurnFrame(AREA, SELF, 1, time), self,
                    AreaView.of(AREA, new Area("room", time), told, CELLS).holding(self, items), Factions.standard(),
                    sight.remembered(memory, foes, time));
        }

        void hurt() {
            self = self.withHp(self.hp() - 3.0);
        }

        boolean sees(Entity foe) {
            return situation(foe).areaView().exists(foe.id());
        }

        Mind.Mode mode() {
            return memory.mind().mode();
        }

        /** Plays until it is where {@code foe} doesn't see it. */
        void hideFrom(Entity foe) {
            for (int i = 0; i < 10 && sees(foe); i++) {
                assertThat(turn(FOE, PLUG).type()).isEqualTo("step");
            }
            assertThat(sees(foe)).isFalse();
        }
    }

    private static void play(Consumer<Stand> play) {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(YellWeightTest.Beans.class)
                .withPropertyValues("behaviours.contemplate.share=0")
                .run(context -> play.accept(new Stand(context.getBean(Chooser.class))));
    }

    @Test
    void unhurtItWaitsForTheWayToClear() {
        play(stand -> {
            for (int i = 0; i < 20; i++) {
                assertThat(stand.turn(FOE, PLUG).type()).isEqualTo("wait");
            }
            assertThat(stand.turn(FOE).type()).as("the way is clear").isEqualTo("step");
        });
    }

    @Test
    void hurtByOneItCannotGetAtItLeavesItsSightAndComesBackOnceTheWayIsClear() {
        play(stand -> {
            assertThat(stand.turn(FOE, PLUG).type()).isEqualTo("wait");
            stand.hurt();
            stand.hideFrom(FOE);
            assertThat(stand.mode()).isEqualTo(Mind.Mode.FLEE);
            for (int i = 0; i < 5; i++) {
                assertThat(stand.turn(FOE, PLUG).type()).as("it stays there").isEqualTo("wait");
            }
            int turns = 0;
            while (!stand.sees(FOE) && turns < 30) {
                stand.turn(FOE);
                turns++;
            }
            assertThat(stand.sees(FOE)).as("it looks again").isTrue();
            double before = stand.self.position().distanceTo(FOE.position());
            for (int i = 0; i < 3; i++) {
                assertThat(stand.turn(FOE).type()).isEqualTo("step");
            }
            assertThat(stand.self.position().distanceTo(FOE.position())).isLessThan(before);
            assertThat(stand.mode()).isEqualTo(Mind.Mode.HUNT);
            assertThat(stand.memory.mind().stuck()).as("it has a way").isNull();
        });
    }

    @Test
    void findingTheWayStillBlockedItLeavesAgainWithoutAnotherBlow() {
        play(stand -> {
            stand.turn(FOE, PLUG);
            stand.hurt();
            stand.hideFrom(FOE);
            int turns = 0;
            int seen = 0;
            while (turns < 60) {
                stand.turn(FOE, PLUG);
                seen += stand.sees(FOE) ? 1 : 0;
                turns++;
            }
            assertThat(seen).as("it looked, and never stood there").isBetween(1, 15);
        });
    }

    @Test
    void onTheWayOutItTurnsBackAsSoonAsThereIsAWay() {
        play(stand -> {
            stand.turn(FOE, PLUG);
            stand.hurt();
            assertThat(stand.turn(FOE, PLUG).type()).isEqualTo("step");
            stand.self = stand.self.withPosition(MOUTH);
            assertThat(stand.turn(FOE).type()).isEqualTo("step");
            assertThat(stand.self.position().x()).as("toward the foe").isGreaterThan(MOUTH.x());
            assertThat(stand.mode()).isEqualTo(Mind.Mode.HUNT);
        });
    }

    @Test
    void ratherThanWithdrawItDrinksWhatHealsIt() {
        play(stand -> {
            stand.turn(FOE, PLUG);
            stand.items = List.of(ItemPrototypes.standard().get("potion-of-healing")
                    .withId("item:00000000-0000-4000-8000-000000000031").withVersion(1));
            stand.hurt();
            stand.hurt();
            assertThat(stand.turn(FOE, PLUG).type()).isEqualTo("drink");
        });
    }

    @Test
    void withAClearLineItThrowsAllItHasBeforeItWithdraws() {
        // The plug stands aside of the line between them, but leaves no room to pass.
        Entity aside = PLUG.withPosition(new Position(6.0, 5.3));
        Entity foe = FOE.withPosition(new Position(8.5, 5.7));
        play(stand -> {
            stand.self = stand.self.withPosition(new Position(4.3, 5.7));
            Item rock = ItemPrototypes.standard().get("rock").withId("item:00000000-0000-4000-8000-000000000031")
                    .withVersion(1);
            stand.items = List.of(rock.combine(rock));
            stand.turn(foe, aside);
            stand.hurt();
            stand.items = List.of(rock);
            assertThat(stand.turn(foe, aside).type()).isEqualTo("throw");
            stand.items = List.of();
            assertThat(stand.turn(foe, aside).type()).isEqualTo("step");
            assertThat(stand.mode()).isEqualTo(Mind.Mode.FLEE);
        });
    }

    private static Map<String, Cell> cells() {
        List<CellMesh.Piece> pieces = new ArrayList<>();
        for (int x = -1; x <= 10; x++) {
            for (int y = -1; y <= 11; y++) {
                boolean room = x >= 0 && x < 5 && y >= 0 && y < 11;
                boolean corridor = x >= 5 && x < 10 && y == 5;
                pieces.add(new CellMesh.Piece(List.of(new Position(x, y), new Position(x + 1, y),
                        new Position(x + 1, y + 1), new Position(x, y + 1)), room || corridor));
            }
        }
        Random ids = new Random(1);
        Map<String, Cell> byId = new TreeMap<>();
        CellMesh.generate(pieces, () -> ResourceKind.CELL.newId(ids)).cells()
                .forEach(cell -> byId.put(cell.id(), cell));
        return byId;
    }
}
