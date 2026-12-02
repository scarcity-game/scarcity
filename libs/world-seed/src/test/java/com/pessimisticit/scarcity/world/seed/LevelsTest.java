package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.gen.Recorder;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.MaterialPatterns;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

/** Generated dive levels (#311): what world-gen lays out, with the stairs, the mouse and the diver placed in it. */
class LevelsTest {

    private static final double DIVER = DiveGame.diver().radius();
    /**
     * Levels about a fifth of the full ranges' mean area, for tests of placement, the log or the
     * draws rather than of size (#441, #442): a level's cost grows faster than its area, and the
     * stairs and spawns are most crowded here.
     */
    private static final LevelShape.Ranges SMALL = new LevelShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);

    @Test
    void theDiverIsNoWiderThanTheCorridorsAreMadeFor() {
        assertThat(DIVER).isLessThanOrEqualTo(Levels.PASSER_RADIUS);
    }

    @Test
    void nothingStartsInsideOrTouchingAWall() {
        // Small levels (#442): placing the stairs and the mouse doesn't depend on a level's size,
        // and full-size levels made this the slowest test in the module.
        for (int seed = 0; seed < 200; seed++) {
            Levels.Level level = Levels.make(seed % 5, new SplittableRandom(seed), SMALL);
            Entity mouse = level.mouse();
            assertClear(level, level.up(), DIVER, "the diver on the stairs up, seed " + seed);
            assertClear(level, level.stairsDown().position(), 0.0, "the stairs down, seed " + seed);
            assertClear(level, mouse.position(), mouse.radius(), "the mouse, seed " + seed);
            assertThat(mouse.position().distanceTo(level.up())).as("the mouse clear of the diver, seed " + seed)
                    .isGreaterThan(DIVER + mouse.radius());
            assertThat(level.walls()).allSatisfy(w -> assertThat(w.prototype()).isEqualTo("wall"));
        }
    }

    @Test
    void aLevelIsAFunctionOfItsDrawsAndRecordsThemAll() {
        Levels.Level a = Levels.make(3, new SplittableRandom(7));
        Levels.Level b = Levels.make(3, new SplittableRandom(7));

        assertThat(a.walls()).usingRecursiveFieldByFieldElementComparator().isEqualTo(b.walls());
        assertThat(a.draws()).isEqualTo(b.draws());
        assertThat(a.up()).isEqualTo(b.up());
        assertThat(a.mouse()).isEqualTo(b.mouse());
        assertThat(a.material()).isEqualTo(b.material());
        assertThat(a.draws()).extracting(Recorder.Named::name).startsWith("level.strategy", "level.material");
        assertThat(a.draws()).extracting(Recorder.Named::name).last().isEqualTo("mouse.intelligence");
        assertThat(a.draws()).extracting(Recorder.Named::name).containsSubsequence("mouse.spawn", "mouse.radius",
                "mouse.mass", "mouse.speed", "stairs.up.mass", "stairs.down.mass",
                "mouse.level", "mouse.strength", "mouse.dexterity", "mouse.intelligence");
        assertThat(a.draws()).extracting(Recorder.Named::name).doesNotHaveDuplicates();
    }

    @Test
    void theStrategyIsDrawnAndTheLogNamesTheTessellationAndGeneratorWithTheirParameters() {
        Set<Object> seen = new HashSet<>();
        for (int seed = 0; seed < 40; seed++) {
            Levels.Level level = Levels.make(0, new SplittableRandom(seed), SMALL);
            Draw.Categorical strategy = (Draw.Categorical) level.draws().getFirst().draw();
            assertThat(strategy.weights()).isEqualTo(Levels.STRATEGY_WEIGHTS);
            String way = Levels.STRATEGIES.get(strategy.value());
            seen.add(way);
            boolean maze = way.endsWith("-maze");
            assertThat(level.tessellation().get("type")).isEqualTo(way.replace("-maze", ""));
            assertThat(level.generator().get("type"))
                    .isEqualTo(maze ? "maze" : way.equals("squares") ? "rooms-and-corridors" : "cave");
            String firstLayoutDraw = level.draws().stream().map(Recorder.Named::name)
                    .filter(n -> !n.startsWith("level.") && !n.startsWith("outline.")).findFirst().orElseThrow();
            assertThat(firstLayoutDraw).isEqualTo(Map.of("squares", "rooms", "voronoi", "voronoi.site[0].x",
                    "penrose", "penrose.offset[0]", "hexagons", "hexagons.origin.x", "rhombille", "rhombille.origin.x",
                    "squares-maze", "maze.start", "rhombille-maze", "rhombille.origin.x").get(way));
            assertThat(level.tessellation().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP).isNotEmpty();
            assertThat(level.generator().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP).isNotEmpty();
        }
        assertThat(seen).containsExactlyInAnyOrder("squares", "voronoi", "penrose", "hexagons", "rhombille",
                "squares-maze", "rhombille-maze");
    }

    @Test
    void aVoronoiLevelDrawsItsRelaxationRoundsAndTheLogShowsThem() {
        Set<Object> rounds = new HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            Levels.Level level = Levels.make(0, new SplittableRandom(seed), SMALL);
            Map<String, Draw> byName = drawsByName(level);
            if (!"voronoi".equals(level.tessellation().get("type"))) {
                assertThat(byName).doesNotContainKey("level.relaxations");
                continue;
            }
            Draw.Categorical drawn = (Draw.Categorical) byName.get("level.relaxations");
            assertThat(drawn.weights()).isEqualTo(Levels.RELAXATION_WEIGHTS);
            assertThat(level.tessellation().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP)
                    .containsEntry("relaxations", drawn.value());
            rounds.add(drawn.value());
        }
        assertThat(rounds).as("rounds seen over 60 seeds").hasSizeGreaterThan(2);
    }

    @Test
    void theMouseIsAsDrawn() {
        for (int seed = 0; seed < 50; seed++) {
            Levels.Level level = Levels.make(0, new SplittableRandom(seed), SMALL);
            Map<String, Draw> byName = drawsByName(level);
            Draw.Gaussian radius = (Draw.Gaussian) byName.get("mouse.radius");
            Draw.Gaussian mass = (Draw.Gaussian) byName.get("mouse.mass");
            assertThat(level.mouse().radius()).isEqualTo(radius.value()).isPositive();
            assertThat(level.mouse().mass()).isEqualTo(mass.value()).isPositive();
            Draw.Gaussian speed = (Draw.Gaussian) byName.get("mouse.speed");
            assertThat(level.mouse().speed()).isEqualTo(speed.value()).isPositive();
            assertThat(speed.mean()).isEqualTo(0.5);
            assertThat(radius.mean()).isEqualTo(0.04);
            assertThat(mass.mean()).isEqualTo(20.0);
            assertThat(radius.sd()).isCloseTo(0.002, within(1e-15));
            assertThat(level.mouse().faction()).isEqualTo("vermin");
            Draw.Gaussian strength = (Draw.Gaussian) byName.get("mouse.strength");
            assertThat(strength.mean()).isEqualTo(0.5);
            assertThat(level.mouse().attributes()).isEqualTo(new Attributes(
                    ((Draw.Gaussian) byName.get("mouse.level")).value(), strength.value(),
                    ((Draw.Gaussian) byName.get("mouse.dexterity")).value(),
                    ((Draw.Gaussian) byName.get("mouse.intelligence")).value()));
        }
    }

    @Test
    void theWallsAreOfTheDrawnMaterialAndWeighTheirAreaOfItThreeMetresTall() {
        Set<String> seen = new HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            Levels.Level level = Levels.make(0, new SplittableRandom(seed), SMALL);
            Draw.Categorical draw = (Draw.Categorical) level.draws().get(1).draw();
            Material material = Materials.all().get(draw.value());
            assertThat(level.material()).isEqualTo(material);
            seen.add(material.name());
            for (Entity wall : level.walls()) {
                // The walls on the level's edge are bedrock (#387): LevelOutlineTest.
                Material made = Materials.BEDROCK.equals(wall.material()) ? Materials.get(Materials.BEDROCK) : material;
                assertThat(wall.material()).isEqualTo(made.name());
                assertThat(wall.name()).isEqualTo(made.name() + " wall");
                assertThat(wall.mass()).isCloseTo(made.density() * area(wall.polygon()) * 3.0, within(1e-3));
            }
        }
        assertThat(seen).hasSizeGreaterThan(4).contains("granite");
    }

    @Test
    void theStairsMassesAreVariedAroundThePrototypes() {
        for (int seed = 0; seed < 30; seed++) {
            Levels.Level level = Levels.make(1, new SplittableRandom(seed), SMALL);
            Map<String, Draw> byName = drawsByName(level);
            Draw.Gaussian up = (Draw.Gaussian) byName.get("stairs.up.mass");
            Draw.Gaussian down = (Draw.Gaussian) byName.get("stairs.down.mass");
            assertThat(up.mean()).isEqualTo(Prototypes.get("stairs-up").mass());
            assertThat(down.sd()).isCloseTo(0.05 * Prototypes.get("stairs-down").mass(), within(1e-6));
            assertThat(level.stairsUp("entity:00000000-0000-4000-8000-000000000001", "area:00000000-0000-4000-8000-000000000002").mass()).isEqualTo(up.value());
            assertThat(level.stairsDown().mass()).isEqualTo(down.value());
            assertThat(level.stairsUp(null, null).position()).isEqualTo(level.up());
        }
    }

    @Test
    void theDiveGamesPatternsComeFromItsSeedAndNotFromItsFirstLevel() {
        GameSeed seed = new GameSeed(5L, "abc123");
        Map<String, String> patterns = DiveGame.game(seed).materialPatterns();
        Levels.Level level = DiveGame.level(new SplittableRandom(5));

        assertThat(patterns).containsOnlyKeys(Materials.all().stream().filter(Material::drawable).map(Material::name).toList())
                .isEqualTo(MaterialPatterns.draw(5L).patterns());
        assertThat(DiveGame.game(seed).seed()).isEqualTo(seed);
        assertThat(level.draws()).extracting(Recorder.Named::name).first().isEqualTo("level.strategy");
        assertThat(level.draws()).extracting(Recorder.Named::name).noneMatch(n -> n.startsWith("game."));
    }

    @Test
    void theHandMadeRoomsMiceStayAtThePrototypesValues() {
        for (int i = 0; i < 3; i++) {
            assertThat(TestArea.mouse(i).radius()).isEqualTo(0.04);
            assertThat(TestArea.mouse(i).mass()).isEqualTo(20.0);
            assertThat(TestArea.mouse(i).speed()).isEqualTo(0.5);
        }
    }

    /** The level's draws by name, for the tests that read one draw's value. */
    private static Map<String, Draw> drawsByName(Levels.Level level) {
        Map<String, Draw> byName = new HashMap<>();
        level.draws().forEach(d -> byName.put(d.name(), d.draw()));
        return byName;
    }

    private static void assertClear(Levels.Level level, Position p, double radius, String what) {
        for (Entity wall : level.walls()) {
            assertThat(distance(p, wall.polygon())).as(what).isGreaterThan(radius);
        }
    }

    /** The area of a counter-clockwise polygon (the shoelace formula). */
    private static double area(List<Position> v) {
        double twice = 0.0;
        for (int i = 0; i < v.size(); i++) {
            Position a = v.get(i);
            Position b = v.get((i + 1) % v.size());
            twice += a.x() * b.y() - b.x() * a.y();
        }
        return twice / 2.0;
    }

    /** From {@code p} to the convex, counter-clockwise polygon {@code v}: 0 inside it. */
    private static double distance(Position p, List<Position> v) {
        boolean inside = true;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < v.size(); i++) {
            Position a = v.get(i);
            Position b = v.get((i + 1) % v.size());
            double ex = b.x() - a.x();
            double ey = b.y() - a.y();
            inside &= ex * (p.y() - a.y()) - ey * (p.x() - a.x()) >= 0.0;
            double s = Math.clamp(((p.x() - a.x()) * ex + (p.y() - a.y()) * ey) / (ex * ex + ey * ey), 0.0, 1.0);
            nearest = Math.min(nearest, Math.hypot(p.x() - a.x() - s * ex, p.y() - a.y() - s * ey));
        }
        return inside ? 0.0 : nearest;
    }
}
