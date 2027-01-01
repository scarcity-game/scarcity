package com.pessimisticit.scarcity.behaviour;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.Contacts;
import com.pessimisticit.scarcity.world.model.rules.Motion;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.BiPredicate;

/**
 * A walled room of floor cells 1 m wide, a hero who only stands there, and mobs that take their turns one after the
 * other: a step is really taken, up to the first contact, as in world.
 */
public final class Arena {

    public static final String HERO = "entity:00000000-0000-4000-8000-000000000001";
    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final Catalogue RULES = Combat.standard();

    private final Map<String, Cell> cells;
    private final Map<String, Entity> entities = new TreeMap<>();
    private final Map<String, Memory> memories = new LinkedHashMap<>();
    /** What each mob did, turn by turn: {@code step}, {@code strike}, {@code wait} or another action. */
    private final Map<String, List<String>> done = new LinkedHashMap<>();
    private final Map<String, List<Position>> stood = new LinkedHashMap<>();
    private int round;

    /**
     * @param width the floor's width, in metres
     * @param height its height
     * @param wall which of its cells are walls, by the lower left corner
     */
    public Arena(int width, int height, BiPredicate<Integer, Integer> wall) {
        this.cells = cells(width, height, wall);
        cells.values().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).forEach(cell -> {
            String id = cell.id().replace("cell:", "entity:");
            entities.put(id, Materials.standard().get("granite").wall(cell).withId(id));
        });
    }

    private static Map<String, Cell> cells(int width, int height, BiPredicate<Integer, Integer> wall) {
        List<CellMesh.Piece> pieces = new ArrayList<>();
        for (int x = -1; x <= width; x++) {
            for (int y = -1; y <= height; y++) {
                boolean rim = x < 0 || y < 0 || x == width || y == height;
                pieces.add(new CellMesh.Piece(List.of(new Position(x, y), new Position(x + 1, y),
                        new Position(x + 1, y + 1), new Position(x, y + 1)), !rim && !wall.test(x, y)));
            }
        }
        Random ids = new Random(1);
        Map<String, Cell> byId = new TreeMap<>();
        CellMesh.generate(pieces, () -> ResourceKind.CELL.newId(ids)).cells()
                .forEach(cell -> byId.put(cell.id(), cell));
        return byId;
    }

    public Arena hero(Position at) {
        entities.put(HERO, new Player("human", "hero").withPosition(at).withMass(70_000.0).withRadius(0.3)
                .withDamageable(true).withHp(1000.0).withMaxHp(1000.0).withId(HERO).withVersion(1));
        return this;
    }

    /** One more mob of {@code prototype}; it takes its turn after those added before it. */
    public Arena mob(String prototype, Position at) {
        String id = "entity:00000000-0000-4000-8000-%012d".formatted(100 + memories.size());
        Entity made = Prototypes.standard().get(prototype).withPosition(at).withId(id).withVersion(1);
        // As a service reads it.
        entities.put(id, WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(made), Entity.class));
        // It has seen the hero and yelled, and is confronted by it, so every intelligence is at its fight.
        memories.put(id, Memory.NONE.withMind(new Mind(Mind.Mode.HUNT, 0.0, null, null).alarmedAt(0.0)
                .awakeSince(0.0).provokedAt(0.0)));
        done.put(id, new ArrayList<>());
        stood.put(id, new ArrayList<>(List.of(at)));
        return this;
    }

    /** Every mob takes {@code rounds} turns, one mob after the other. */
    public Arena play(Intelligence intelligence, int rounds) {
        for (int i = 0; i < rounds; i++) {
            round++;
            memories.keySet().forEach(id -> turn(intelligence, id));
        }
        return this;
    }

    private void turn(Intelligence intelligence, String id) {
        Situation turn = situation(id);
        List<Plan> plans = intelligence.options(turn);
        Plan plan = chosen(plans);
        done.get(id).add(plan.actionSpec().type());
        memories.put(id, turn.memory().withMind(plan.mind()));
        if (plan.actionSpec().type().equals(Step.INSTANCE.name())) {
            step(turn, plan);
        }
        stood.get(id).add(entities.get(id).position());
    }

    /** A blow if there is one, else a step, else whatever comes first. */
    private static Plan chosen(List<Plan> plans) {
        return of(plans, "strike").orElseGet(() -> of(plans, Step.INSTANCE.name()).orElse(plans.getFirst()));
    }

    private static Optional<Plan> of(List<Plan> plans, String type) {
        return plans.stream().filter(plan -> plan.actionSpec().type().equals(type)).findFirst();
    }

    private void step(Situation turn, Plan plan) {
        String id = turn.entity().id();
        assertThatCode(() -> RULES.start(plan.actionSpec(), new Actor(id, turn.entity(), turn.areaView())))
                .as("round " + round + " " + id).doesNotThrowAnyException();
        Position to = WorldJson.MODEL.fromJson(plan.actionSpec().params(), Step.Params.class).to();
        Position from = turn.entity().position();
        double distance = from.distanceTo(to);
        Motion metreASecond = new Motion(from.vectorTo(to).over(distance));
        double free = new Contacts(turn.areaView()).first(id, metreASecond).time();
        entities.put(id, entities.get(id).withPosition(new Leg(from, to).atMost(Math.min(distance, free))));
    }

    /** The turn of the mob {@code id} as things are. */
    public Situation situation(String id) {
        double now = round;
        Entity self = entities.get(id);
        Map<String, Entity> told = new TreeMap<>(entities);
        Memory memory = memories.get(id);
        return new Situation(new TurnFrame(AREA, id, 1, now), self,
                AreaView.of(AREA, new Area("arena", now), told, cells), Factions.standard(), memory);
    }

    public List<String> mobs() {
        return List.copyOf(memories.keySet());
    }

    public Entity entity(String id) {
        return entities.get(id);
    }

    /** Whether the mob {@code id} can strike the hero from where it stands. */
    public boolean inReach(String id) {
        return new Reach(entities.get(id), entities.get(HERO)).inReach(situation(id).areaView());
    }

    public long inReach() {
        return mobs().stream().filter(this::inReach).count();
    }

    /** What the mob {@code id} did on its last {@code turns} turns. */
    public List<String> lastDone(String id, int turns) {
        List<String> all = done.get(id);
        return all.subList(all.size() - turns, all.size());
    }

    /** Where the mob {@code id} has stood: at the start, then after each of its turns. */
    List<Position> track(String id) {
        return stood.get(id);
    }

    /** How far the farthest moving mob went in all of its last {@code turns} turns, in metres. */
    public double moved(int turns) {
        return mobs().stream().mapToDouble(id -> {
            List<Position> track = track(id);
            double metres = 0.0;
            for (int i = track.size() - turns; i < track.size(); i++) {
                metres += track.get(i - 1).distanceTo(track.get(i));
            }
            return metres;
        }).max().orElse(0.0);
    }

    /** What the mob {@code id} has in mind now. */
    public Mind mind(String id) {
        return memories.get(id).mind();
    }
}
