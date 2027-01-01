package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.gen.Patch;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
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

/** The walled fortress in Penrose caves (docs/areas.md, "Fortresses"). */
class FortressFloorTest {

    private static final String WAY = "penrose-fortress";

    private static final List<Integer> DEPTHS = List.of(0, 3, 6, 9, 12, 16);

    /** How many areas of the fortress' way are made at each depth. */
    private static final int AREAS = 16;

    private static final SpawnTable DUNGEON = SpawnTable.of(SpawnTable.DUNGEON);

    /** What only a fortress has. */
    private static final List<String> OWN = List.of(Scenery.BUNK, Scenery.WEAPON_RACK, Scenery.BARREL, Scenery.CRATE,
            Scenery.TABLE, Scenery.TAPESTRY);

    /** A seed and what its area is. */
    private record Made(int seed, GeneratedArea generated) {

        boolean fortress() {
            return generated.generator().toString().contains("fortress=");
        }

        /** The patch the fortress is on, from the area's log. */
        Patch patch() {
            Map<?, ?> params = (Map<?, ?>) generated.generator().get("params");
            List<?> corners = (List<?>) ((Map<?, ?>) params.get("fortress")).get("corners");
            return new Patch(corners.stream().map(Position.class::cast).toList());
        }

        boolean inside(Position position) {
            return patch().covers(position);
        }

        List<Entity> mobs() {
            return generated.mobs().stream().<Entity>map(Inhabitant::creature).toList();
        }

        String which() {
            return "seed " + seed + ", depth " + generated.depth();
        }
    }

    private static Map<Integer, List<Made>> all;
    private static List<Made> fortresses;

    @BeforeAll
    static void make() {
        all = new HashMap<>();
        int next = 0;
        for (int depth : DEPTHS) {
            List<Integer> seeds = IntStream.iterate(next, seed -> seed + 1)
                    .filter(seed -> WAY.equals(way(seed))).limit(AREAS).boxed().toList();
            next = seeds.getLast() + 1;
            all.put(depth, seeds.parallelStream().map(seed -> new Made(seed,
                    GeneratedAreas.mainDungeon().make(depth, new SplittableRandom(seed)))).toList());
        }
        fortresses = DEPTHS.stream().flatMap(depth -> all.get(depth).stream()).filter(Made::fortress).toList();
    }

    private static String way(int seed) {
        return GeneratedAreas.STRATEGIES.get(
                new Draws(new SplittableRandom(seed)).categorical(GeneratedAreas.STRATEGY_WEIGHTS).value());
    }

    @Test
    void aboutOneAreaInTenHasAFortressAtEveryDepth() {
        double asked = IntStream.range(0, 20_000).filter(seed -> WAY.equals(way(seed))).count() / 20_000.0;

        DEPTHS.forEach(depth -> assertThat(asked * all.get(depth).stream().filter(Made::fortress).count() / AREAS)
                .as("depth " + depth).isBetween(0.075, 0.12));
    }

    @Test
    void fiveToEightGuardsOfOneFactionStandInsideAndTheOtherMobsOutside() {
        assertThat(fortresses).allSatisfy(made -> {
            List<Entity> guards = made.mobs().stream().filter(mob -> made.inside(mob.position())).toList();
            assertThat(guards).as(made.which()).hasSizeBetween(5, 8);
            assertThat(guards.stream().map(Entity::faction).distinct()).as(made.which()).hasSize(1);
        });
    }

    @Test
    void theGuardsAreSomeOfTheAreasMobsNotMoreOfThem() {
        AreaShape.Box box = new AreaShape.Box(60.0, 50.0);
        double widest = Population.maxRadius(box, AreaShape.Ranges.FULL);
        for (int seed = 0; seed < 100; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            Population drawn = Population.draw(DUNGEON, seed % 17, box, widest, rng);
            int size = 5 + seed % 4;
            drawn.guarded(size, widest, rng).ifPresent(guarded -> assertThat(guarded.variants().size() + size)
                    .isEqualTo(drawn.variants().size()));
        }
    }

    @Test
    void itsFurnishingsAreInsideItAloneWithOneAltarInTheMiddle() {
        DungeonBranch main = DUNGEON.dungeonBranch();
        Set<String> marks = new HashSet<>();
        main.marks().values().forEach(marks::addAll);
        Set<String> inside = new HashSet<>(OWN);
        inside.addAll(marks);
        inside.add(Scenery.ALTAR);
        main.fortressFittings().values().forEach(pieces -> pieces.values().forEach(inside::addAll));
        assertThat(fortresses).allSatisfy(made -> {
            for (Entity piece : made.generated().scenery()) {
                if (made.inside(piece.position())) {
                    assertThat(inside).as(made.which()).contains(piece.prototype());
                } else {
                    assertThat(OWN).as(made.which()).doesNotContain(piece.prototype());
                }
            }
            List<Entity> altars = made.generated().scenery().stream()
                    .filter(piece -> Scenery.ALTAR.equals(piece.prototype())).toList();
            List<Position> corners = made.patch().corners();
            Position middle = new Position(corners.stream().mapToDouble(Position::x).average().orElseThrow(),
                    corners.stream().mapToDouble(Position::y).average().orElseThrow());
            assertThat(altars).as(made.which()).singleElement()
                    .satisfies(altar -> assertThat(altar.position().distanceTo(middle)).isLessThan(0.01));
        });
    }

    @Test
    void nothingSolidShutsAWayAndEveryRoomAndStairsIsInReach() {
        assertThat(fortresses).allSatisfy(made -> {
            GeneratedArea generated = made.generated();
            for (double radius : new double[] {GeneratedAreas.PASSER_RADIUS, generated.passage()}) {
                List<Entity> solid = generated.scenery().stream().filter(piece -> !piece.overlap()).toList();
                Set<String> shut = new HashSet<>();
                generated.cells().stream()
                        .filter(cell -> cell.kind().open() && solid.stream().anyMatch(
                                piece -> cell.distanceTo(piece.position()) <= piece.radius() + radius + 0.05))
                        .forEach(cell -> shut.add(cell.id()));
                Set<String> open = reached(generated, radius, Set.of());
                Set<String> left = reached(generated, radius, shut);
                assertThat(open).as(made.which() + ", inside").containsAll(generated.cells().stream()
                        .filter(cell -> cell.kind().open() && made.inside(cell.position())
                                && cell.clearance() >= radius && cell.neighbours().stream().anyMatch(
                                        edge -> edge.width() != null && edge.width() >= 2 * radius))
                        .map(Cell::id).toList());
                open.removeAll(shut);
                assertThat(left).as(made.which() + ", past what is solid").containsAll(open);
                assertThat(stairs(generated)).as(made.which())
                        .allSatisfy(at -> assertThat(left).contains(cellAt(generated, at).id()));
            }
        });
    }

    @Test
    void everyStairsIsOutsideAndInReachWithoutGoingThroughIt() {
        assertThat(fortresses).allSatisfy(made -> {
            GeneratedArea generated = made.generated();
            Set<String> shut = new HashSet<>();
            generated.cells().stream().filter(cell -> made.inside(cell.position()))
                    .forEach(cell -> shut.add(cell.id()));
            Set<String> round = reached(generated, generated.passage(), shut);
            assertThat(stairs(generated)).as(made.which()).allSatisfy(at -> {
                assertThat(made.inside(at)).isFalse();
                assertThat(round).contains(cellAt(generated, at).id());
            });
        });
    }

    @Test
    void itsWallIsWholeAndOfItsOwnStone() {
        assertThat(fortresses).allSatisfy(made -> {
            Map<String, Entity> walls = new HashMap<>();
            made.generated().walls().forEach(wall -> walls.put(wall.cell(), wall));
            String stone = "brick".equals(made.generated().material().name()) ? "granite" : "brick";
            List<Cell> solid = made.generated().cells().stream()
                    .filter(cell -> !cell.kind().open() && made.inside(cell.position())).toList();
            assertThat(solid).as(made.which()).isNotEmpty().allSatisfy(cell -> {
                assertThat(cell.kind()).isEqualTo(Cell.Kind.WALL);
                assertThat(walls.get(cell.id()).material()).isEqualTo(stone);
            });
        });
    }

    @Test
    void findsLieInsideAsAnywhere() {
        long inside = 0;
        long finds = 0;
        double floorInside = 0.0;
        double floor = 0.0;
        for (Made made : fortresses) {
            inside += made.generated().finds().stream().filter(find -> made.inside(find.stash().position())).count();
            finds += made.generated().finds().size();
            floorInside += Ground.floorArea(made.generated().cells().stream()
                    .filter(cell -> made.inside(cell.position())).toList());
            floor += Ground.floorArea(made.generated().cells());
        }

        // No more of them than the floor inside has a share of, give or take the draw.
        assertThat((double) inside / finds / (floorInside / floor)).isBetween(0.75, 1.25);
    }

    @Test
    void anAreaMadeAnotherWayIsAsItWouldBeWithoutTheFortressesButForTheFirstDraw() {
        DungeonBranch main = DUNGEON.dungeonBranch();
        DungeonBranch plain = (DungeonBranch) Proxy.newProxyInstance(DungeonBranch.class.getClassLoader(),
                new Class<?>[] {DungeonBranch.class}, (_, method, arguments) ->
                        "fortressFittings".equals(method.getName()) ? Map.of() : method.invoke(main, arguments));
        GeneratedAreas without = new GeneratedAreas(AreaShape.Ranges.FULL, new SpawnTable(plain));
        List<String> ways = GeneratedAreas.STRATEGIES;
        List<Double> weights = GeneratedAreas.STRATEGY_WEIGHTS;
        List<Integer> same = IntStream.range(0, 200).filter(seed -> way(seed).equals(ways.get(new Draws(
                new SplittableRandom(seed)).categorical(weights.subList(0, weights.size() - 1)).value())))
                .limit(12).boxed().toList();

        assertThat(same).hasSize(12).allSatisfy(seed -> assertThat(without.make(3, new SplittableRandom(seed)))
                .isEqualTo(GeneratedAreas.mainDungeon().make(3, new SplittableRandom(seed))));
    }

    private static List<Position> stairs(GeneratedArea generated) {
        return Stream.concat(generated.stairsUp().stream(), generated.stairsDown().stream())
                .map(Entity::position).toList();
    }

    private static Cell cellAt(GeneratedArea generated, Position position) {
        return OpenFloor.at(generated.cells().stream().filter(cell -> cell.kind().open()).toList(), position);
    }

    /** The ids of the cells a mover of {@code radius} can plan a way to from the stairs up, past {@code shut}. */
    private static Set<String> reached(GeneratedArea generated, double radius, Set<String> shut) {
        Map<String, Cell> cells = new HashMap<>();
        generated.cells().forEach(cell -> cells.put(cell.id(), cell));
        Cell up = cellAt(generated, generated.up());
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
