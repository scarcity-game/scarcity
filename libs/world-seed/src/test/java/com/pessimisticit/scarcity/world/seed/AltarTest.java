package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The altar on its patch of worked floor in a Voronoi cave (docs/areas.md, "Altars"). */
class AltarTest {

    private static final String WAY = "voronoi-altar";

    /** How many areas of the altar's way are made. */
    private static final int AREAS = 120;

    private static final SpawnTable DUNGEON = SpawnTable.of(SpawnTable.DUNGEON);

    /** A seed and what its area is. */
    private record Made(int seed, GeneratedArea generated) {

        List<Entity> pieces(String... prototypes) {
            return generated.scenery().stream().filter(piece -> List.of(prototypes).contains(piece.prototype()))
                    .toList();
        }

        /** The floor of the patch: what has a floor of its own. */
        List<Cell> patch() {
            return generated.cells().stream().filter(cell -> cell.floor() != null).toList();
        }

        boolean onPatch(Position position) {
            return patch().stream().anyMatch(cell -> cell.distanceTo(position) == 0.0);
        }

        Position altar() {
            return pieces(Scenery.ALTAR).getFirst().position();
        }
    }

    private static List<Made> all;
    private static List<Made> altars;

    @BeforeAll
    static void make() {
        all = IntStream.iterate(0, seed -> seed + 1).filter(seed -> WAY.equals(way(seed))).limit(AREAS)
                .mapToObj(seed -> new Made(seed,
                        GeneratedAreas.mainDungeon().make(seed % 17, new SplittableRandom(seed))))
                .toList();
        altars = all.stream().filter(made -> !made.pieces(Scenery.ALTAR).isEmpty()).toList();
    }

    private static String way(int seed) {
        return GeneratedAreas.STRATEGIES.get(
                new Draws(new SplittableRandom(seed)).categorical(GeneratedAreas.STRATEGY_WEIGHTS).value());
    }

    @Test
    void aboutOneAreaInTenHasAnAltar() {
        double asked = IntStream.range(0, 20_000).filter(seed -> WAY.equals(way(seed))).count() / 20_000.0;

        assertThat(asked * altars.size() / all.size()).isBetween(0.085, 0.11);
    }

    @Test
    void oneAltarStandsInTheMiddleOfAPatchFlooredAsTheRestIsNot() {
        assertThat(altars).allSatisfy(made -> {
            assertThat(made.pieces(Scenery.ALTAR)).as("seed " + made.seed()).hasSize(1);
            double area = 0.0;
            double x = 0.0;
            double y = 0.0;
            for (Cell cell : made.patch()) {
                double share = new ConvexOutline(cell.polygon()).area();
                area += share;
                x += share * cell.position().x();
                y += share * cell.position().y();
                assertThat(cell.kind()).isEqualTo(Cell.Kind.FLOOR);
                assertThat(cell.floor()).isEqualTo(Floor.FLAGSTONE);
            }
            assertThat(new Position(x / area, y / area).distanceTo(made.altar())).isCloseTo(0.0, within(0.01));
            assertThat(made.generated().floor()).isNotEqualTo(Floor.FLAGSTONE);
        });
    }

    @Test
    void threeToFiveMobsOfOneFactionGuardItAndTheOthersAreElsewhere() {
        assertThat(altars).allSatisfy(made -> {
            List<Entity> guards = made.generated().mobs().stream().<Entity>map(Inhabitant::creature)
                    .filter(mob -> made.onPatch(mob.position())).toList();
            assertThat(guards).as("seed " + made.seed()).hasSizeBetween(3, 5);
            assertThat(guards.stream().map(Entity::faction).distinct()).as("seed " + made.seed()).hasSize(1);
        });
    }

    @Test
    void theGuardsAreSomeOfTheAreasMobsNotMoreOfThem() {
        for (int seed = 0; seed < 100; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            AreaShape.Box box = new AreaShape.Box(50.0, 40.0);
            double widest = Population.maxRadius(box, AreaShape.Ranges.FULL);
            Population all = Population.draw(DUNGEON, seed % 17, box, widest, rng);
            all.guarded(3, widest, rng).ifPresent(guarded -> assertThat(guarded.variants().size() + 3)
                    .isEqualTo(all.variants().size()));
        }
    }

    @Test
    void stairsAndFindsAreOffThePatchAndTheStairsInReachPastTheAltar() {
        assertThat(altars).allSatisfy(made -> {
            GeneratedArea generated = made.generated();
            List<Position> stairs = Stream.concat(generated.stairsUp().stream(), generated.stairsDown().stream())
                    .map(Entity::position).toList();
            assertThat(Stream.concat(stairs.stream(),
                    generated.finds().stream().map(find -> find.stash().position())))
                    .as("seed " + made.seed()).noneMatch(made::onPatch);
            for (double radius : new double[] {GeneratedAreas.PASSER_RADIUS, generated.passage()}) {
                Set<String> reached = reached(made, radius);
                assertThat(stairs).as("seed %s, radius %s", made.seed(), radius)
                        .allSatisfy(at -> assertThat(reached).contains(cellAt(generated, at).id()));
            }
        });
    }

    @Test
    void theFixturesStandEvenlyRoundTheAltar() {
        int ringed = 0;
        for (Made made : altars) {
            List<Entity> solid = made.pieces(Scenery.BRAZIER, Scenery.CANDLE_STAND, Scenery.STANDARD, Scenery.STATUE)
                    .stream().filter(piece -> made.onPatch(piece.position())).toList();
            if (solid.isEmpty()) {
                continue;
            }
            ringed++;
            double out = solid.getFirst().position().distanceTo(made.altar());
            List<Double> angles = solid.stream().map(piece -> made.altar().angleTo(piece.position()))
                    .map(angle -> (angle + 2 * Math.PI) % (2 * Math.PI)).sorted().toList();
            for (int each = 0; each < solid.size(); each++) {
                assertThat(solid.get(each).position().distanceTo(made.altar())).isCloseTo(out, within(1e-6));
                double next = angles.get((each + 1) % angles.size()) + (each + 1 < angles.size() ? 0 : 2 * Math.PI);
                assertThat(next - angles.get(each)).as("seed " + made.seed())
                        .isCloseTo(2 * Math.PI / solid.size(), within(1e-6));
            }
        }
        assertThat((double) ringed / altars.size()).isGreaterThan(0.9);
    }

    @Test
    void anAreaMadeAnotherWayIsAsItWouldBeWithoutTheAltarsButForTheFirstDraw() {
        DungeonBranch main = DUNGEON.dungeonBranch();
        DungeonBranch plain = (DungeonBranch) Proxy.newProxyInstance(DungeonBranch.class.getClassLoader(),
                new Class<?>[] {DungeonBranch.class}, (_, method, arguments) ->
                        "altarFixtures".equals(method.getName()) ? Map.of() : method.invoke(main, arguments));
        GeneratedAreas without = new GeneratedAreas(AreaShape.Ranges.FULL, new SpawnTable(plain));
        List<String> ways = GeneratedAreas.STRATEGIES;
        List<Double> weights = GeneratedAreas.STRATEGY_WEIGHTS;
        // The altar's way is the last but one, before the fortress'.
        List<Double> withoutAltars = new ArrayList<>(weights);
        withoutAltars.remove(ways.indexOf(WAY));
        List<String> others = new ArrayList<>(ways);
        others.remove(WAY);
        List<Integer> same = IntStream.range(0, 200).filter(seed -> way(seed).equals(others.get(new Draws(
                new SplittableRandom(seed)).categorical(withoutAltars).value())))
                .limit(12).boxed().toList();

        assertThat(same).hasSize(12).allSatisfy(seed -> assertThat(without.make(3, new SplittableRandom(seed)))
                .isEqualTo(GeneratedAreas.mainDungeon().make(3, new SplittableRandom(seed))));
    }

    private static Cell cellAt(GeneratedArea generated, Position position) {
        return OpenFloor.at(generated.cells().stream().filter(cell -> cell.kind().open()).toList(), position);
    }

    /** The ids of the cells a mover of {@code radius} can plan a way to from the stairs up, past what is solid. */
    private static Set<String> reached(Made made, double radius) {
        Map<String, Cell> cells = new HashMap<>();
        made.generated().cells().forEach(cell -> cells.put(cell.id(), cell));
        List<Entity> solid = new ArrayList<>(made.generated().scenery());
        solid.removeIf(Entity::overlap);
        Set<String> shut = new HashSet<>();
        cells.values().stream()
                .filter(cell -> cell.kind().open() && solid.stream()
                        .anyMatch(piece -> cell.distanceTo(piece.position()) <= piece.radius() + radius + 0.05))
                .forEach(cell -> shut.add(cell.id()));
        Cell up = cellAt(made.generated(), made.generated().up());
        Set<String> reached = new HashSet<>(Set.of(up.id()));
        Deque<Cell> queue = new ArrayDeque<>(List.of(up));
        while (!queue.isEmpty()) {
            for (Cell.Neighbour neighbour : queue.remove().neighbours()) {
                if (neighbour.width() == null || neighbour.width() < 2 * radius || shut.contains(neighbour.cell())) {
                    continue;
                }
                Cell next = cells.get(neighbour.cell());
                if (next.clearance() >= radius && reached.add(next.id())) {
                    queue.add(next);
                }
            }
        }
        return reached;
    }
}
