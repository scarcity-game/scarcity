package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.hunting.Leg;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Contacts;
import com.pessimisticit.scarcity.world.model.rules.Motion;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import com.pessimisticit.scarcity.world.model.rules.Step;
import io.micrometer.observation.ObservationRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.TreeMap;

/**
 * A walled room, 10 by 10 m of floor in cells of 1 m, with a wall across it at x 4 to 5 from y 0 to 7: the way between
 * the halves is at its top. A turn in it is told as world tells it: only what the beast perceives, and its memory.
 */
final class Den {

    static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    static final String SELF = "entity:00000000-0000-4000-8000-0000000000e1";
    static final String MATE = "entity:00000000-0000-4000-8000-0000000000e2";
    static final String HERO = "entity:00000000-0000-4000-8000-0000000000e3";
    static final PredatorProperties SETTINGS = new PredatorProperties(new PredatorProperties.StepSettings(2.0),
            new PredatorProperties.SearchSettings(120.0, 20.0), new PredatorProperties.AlarmSettings(60.0),
            new PredatorProperties.SleepSettings(30.0),
            new PredatorProperties.PackSettings(4.0, 6.0),
            new PredatorProperties.FleeSettings(0.8), new PredatorProperties.WaitSettings(1.0));

    private static final Map<String, Cell> CELLS = cells();

    private Den() {
    }

    static Hunter hunter(long seed) {
        return hunter(seed, true);
    }

    static Hunter hunter(long seed, boolean yelling) {
        return new Hunter(SETTINGS, new Paths(ObservationRegistry.NOOP, "predator"), new SplittableRandom(seed), yelling,
                true);
    }

    /** A beast as the service reads it, with {@code share} of its hp. */
    static Entity beast(String prototype, String id, Position at, double share) {
        Entity whole = Prototypes.get(prototype).withPosition(at).withId(id).withVersion(1);
        return WorldJson.fromJson(WorldJson.toJson(whole.withHp(share * whole.maxHp())), Entity.class);
    }

    static Entity hero(Position at) {
        return new Player("human", "hero").withPosition(at).withMass(70_000.0).withRadius(0.3).withDamageable(true)
                .withHp(10.0).withId(HERO).withVersion(1);
    }

    /** {@code self}'s turn at {@code time}, among {@code others}, having remembered {@code before}. */
    static Situation turn(Entity self, double time, Memory before, Entity... others) {
        Map<String, Entity> told = new TreeMap<>();
        List<Shape.Polygon> walls = new ArrayList<>();
        CELLS.values().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).forEach(cell -> {
            Entity wall = Materials.get("granite").wall(cell).withId(cell.id().replace("cell:", "entity:"));
            told.put(wall.id(), wall);
            walls.add(new Shape.Polygon(cell.polygon()));
        });
        Sight sight = new Sight(self, 8.0, walls);
        List<Entity> foes = new ArrayList<>();
        for (Entity other : others) {
            if (sight.perceives(other)) {
                told.put(other.id(), other);
                if (Factions.hostile(Factions.standard(), self, other)) {
                    foes.add(other);
                }
            }
        }
        told.put(self.id(), self);
        return new Situation(new TurnFrame(AREA, self.id(), 1, time), self,
                AreaView.of(AREA, new Area("den", time), told, CELLS), Factions.standard(),
                sight.remembered(before, foes, time));
    }

    /** What it remembers after {@code turn}, answered with {@code plan}. */
    static Memory after(Situation turn, Plan plan) {
        return turn.memory().withMind(plan.mind());
    }

    static Mind mind(Plan plan) {
        return plan.mind();
    }

    static Position to(Plan plan) {
        return WorldJson.fromJson(plan.actionSpec().params(), Step.Params.class).to();
    }

    /** Where a step to {@code to} ends in {@code turn}'s area: there, or short of it at the first thing it touches. */
    static Position stop(Situation turn, Position to) {
        Position from = turn.entity().position();
        double distance = from.distanceTo(to);
        Motion metreASecond = new Motion((to.x() - from.x()) / distance, (to.y() - from.y()) / distance);
        double free = Contacts.first(turn.areaView(), Map.of(), turn.entity().id(), metreASecond).time();
        return new Leg(from, to).atMost(Math.min(distance, free));
    }

    private static Map<String, Cell> cells() {
        List<CellMesh.Piece> pieces = new ArrayList<>();
        for (int x = -1; x <= 10; x++) {
            for (int y = -1; y <= 10; y++) {
                boolean rim = x < 0 || y < 0 || x > 9 || y > 9;
                pieces.add(new CellMesh.Piece(List.of(new Position(x, y), new Position(x + 1, y),
                        new Position(x + 1, y + 1), new Position(x, y + 1)), !rim && !(x == 4 && y < 7)));
            }
        }
        Random ids = new Random(1);
        Map<String, Cell> byId = new TreeMap<>();
        CellMesh.generate(pieces, () -> Ids.newId(ResourceKind.CELL, ids)).cells()
                .forEach(cell -> byId.put(cell.id(), cell));
        return byId;
    }
}
