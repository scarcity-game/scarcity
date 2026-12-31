package com.pessimisticit.scarcity.grazer;

import com.pessimisticit.scarcity.behaviour.TestBehaviours;
import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Chooser;
import com.pessimisticit.scarcity.controller.Planner;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.engine.Write;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.LookRound;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.TreeMap;

/**
 * One creature and a hero in a walled meadow, 20 by 12 m, with a wall across it at x 10 to 11 from y 0 to 8: the way
 * between the halves is at its top. The creature is played by grazer's own settings through the engine. The hero can
 * throw a pebble at it from anywhere ({@link #pelt}).
 */
final class Meadow implements Decider {

    static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    static final String HERO = "entity:00000000-0000-4000-8000-000000000001";
    static final String SELF = "entity:00000000-0000-4000-8000-0000000000e1";
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000aa");
    private static final double RANGE = 8.0;
    private static final String PEBBLE = "item:00000000-0000-4000-8000-000000000008";
    private static final Map<String, Cell> CELLS = cells();

    private final Planner planner;
    private final SplittableRandom rng;
    private final Map<String, Entity> entities;
    /** The type of each action the creature took. */
    private final List<String> done;
    private Memory memory;
    private Area area;
    private long nextSeq;

    Meadow(String prototype, Position at, Position hero) {
        TestBehaviours settings = new TestBehaviours();
        SplittableRandom draws = new SplittableRandom(3);
        this.planner = new Planner(new Chooser(new Grazer().intelligence(settings.drawing(draws)).choices(),
                Map.of("sleep", 1.0, "yell", 1.0, "strike", 1.0, "step", 1.0, "wait", 1.0), draws), 1.0);
        this.rng = new SplittableRandom(5);
        this.entities = new TreeMap<>();
        this.done = new ArrayList<>();
        this.memory = Memory.NONE;
        this.area = new Area("room", 0.0, 0, new Turn(HERO, USER, 0.0), List.of()).withId(AREA).withVersion(1);
        this.nextSeq = 1;
        entities.put(HERO, hero(hero));
        entities.put(SELF, creature(prototype, SELF, at));
        CELLS.values().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).forEach(cell -> {
            String id = cell.id().replace("cell:", "entity:");
            entities.put(id, Materials.standard().get("granite").wall(cell.polygon()).withId(id).withVersion(1));
        });
    }

    /** One as the service reads it. */
    static Entity creature(String prototype, String id, Position at) {
        Entity made = Prototypes.standard().get(prototype).withPosition(at).withId(id).withVersion(1);
        return WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(made), Entity.class);
    }

    static Entity hero(Position at) {
        return new Player("human", "hero").withPosition(at).withMass(70_000.0).withRadius(0.3).withDamageable(true)
                .withSpeed(1.0).withHp(1000.0).withMaxHp(1000.0).withAttributes(new Attributes(4.0, 4.0, 4.0, 4.0))
                .withActions(List.of("step", "wait", "strike", "throw")).withController(USER).withId(HERO)
                .withVersion(1);
    }

    Entity self() {
        return entities.get(SELF);
    }

    Entity hero() {
        return entities.get(HERO);
    }

    Memory memory() {
        return memory;
    }

    double apart() {
        return self().position().distanceTo(hero().position());
    }

    /** Whether the creature sees the hero. */
    boolean seen() {
        return look(self(), area.time(), entities).perceives(hero());
    }

    /** What it did since this was last asked. */
    List<String> done() {
        List<String> since = List.copyOf(done);
        done.clear();
        return since;
    }

    /** The hero is somewhere else at once, and the creature doesn't see how. */
    void put(Position hero) {
        entities.put(HERO, hero().withPosition(hero));
    }

    void waitFor(int seconds) {
        for (int i = 0; i < seconds; i++) {
            act(Wait.INSTANCE.spec(new Wait.Params(1.0)));
        }
    }

    void goTo(Position to) {
        act(Step.INSTANCE.spec(new Step.Params(to)));
    }

    /** The hero throws a pebble at it. */
    void pelt() {
        act(Throw.specFor(PEBBLE, SELF));
    }

    /** The hero does {@code actionSpec}, and the area runs to its next turn. */
    void act(ActionSpec actionSpec) {
        Item pebble = ItemPrototypes.standard().get("pebble").withId(PEBBLE).withVersion(1);
        AdvanceResult result = new Engine(Combat.standard(), this).advance(new AreaSnapshot(area,
                List.copyOf(entities.values()), new TreeMap<>(Map.of(HERO, List.of(pebble))), Map.of(),
                new TreeMap<>(), Factions.standard()), Intent.of(HERO, actionSpec, USER), rng, nextSeq);
        area = result.area();
        nextSeq = result.lastSeq() + 1;
        for (Write write : result.writes()) {
            if (write.op() == Write.Op.DESTROYED) {
                entities.remove(write.id());
            } else if (!write.cell() && !write.item()) {
                entities.put(write.id(), write.entity());
            }
        }
    }

    @Override
    public boolean decides(Controller controller) {
        return controller instanceof Controller.Service;
    }

    @Override
    public Optional<Decision> decide(AreaView view, Turn turn) {
        Entity self = view.peek(SELF).withId(SELF);
        Map<String, Entity> all = new TreeMap<>();
        view.entities().forEach((id, entity) -> all.put(id, entity.withId(id)));
        LookRound look = look(self, view.time(), all);
        Map<String, Entity> told = new TreeMap<>(all);
        told.values().removeIf(other -> other.overlap() || other.polygon() == null && !look.perceives(other));
        told.put(SELF, self);
        List<Entity> foes = told.values().stream().filter(other -> other.id().equals(HERO)).toList();
        memory = look.sight().remembered(memory, foes, turn.since());
        TurnAnswer answer = planner.decide(new Situation(new TurnFrame(AREA, SELF, 1, turn.since()), self,
                AreaView.of(AREA, new Area("room", turn.since()), told, CELLS), view.factions(), memory)).answer();
        memory = answer.mind() == null ? memory : memory.withMind(answer.mind());
        done.add(answer.actionSpec().type());
        return Optional.of(new Decision(answer.actionSpec(), answer.reported()));
    }

    @Override
    public void attacked(String id, UnseenAttack unseenAttack) {
        if (id.equals(SELF)) {
            memory = memory.attacked(unseenAttack);
        }
    }

    @Override
    public void heard(String id, Heard heard) {
        if (id.equals(SELF)) {
            memory = memory.hearing(heard);
        }
    }

    private static LookRound look(Entity self, double time, Map<String, Entity> all) {
        return new LookRound(self, RANGE, time, all.values(), List.of());
    }

    private static Map<String, Cell> cells() {
        List<CellMesh.Piece> pieces = new ArrayList<>();
        for (int x = -1; x <= 20; x++) {
            for (int y = -1; y <= 12; y++) {
                boolean rim = x < 0 || y < 0 || x > 19 || y > 11;
                pieces.add(new CellMesh.Piece(List.of(new Position(x, y), new Position(x + 1, y),
                        new Position(x + 1, y + 1), new Position(x, y + 1)), !rim && !(x == 10 && y < 8)));
            }
        }
        Random ids = new Random(1);
        Map<String, Cell> byId = new TreeMap<>();
        CellMesh.generate(pieces, () -> ResourceKind.CELL.newId(ids)).cells()
                .forEach(cell -> byId.put(cell.id(), cell));
        return byId;
    }
}
