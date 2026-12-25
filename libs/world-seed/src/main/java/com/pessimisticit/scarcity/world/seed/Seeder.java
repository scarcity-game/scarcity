package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.MaterialPatterns;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Seeds the test game and the dive game in one transaction, each area with its queue already written
 * ({@link TestArea#area}, {@link Inhabitant#beginsWith}); the caller offers the first turns ({@link #seedAreas}). Idempotent: if a
 * game exists nothing of it is written (no version bumps on restart). Run it
 * after Flyway. There is no upgrade path: the world started clean with this
 * shape (#111).
 */
public final class Seeder {

    /**
     * Told of each generated area once all of it is created, in the seeding transaction, so the
     * caller can begin its log with how it was made (docs/log.md, {@code snapshot}).
     */
    @FunctionalInterface
    public interface Generated {
        void made(String areaId, Levels.Level level);
    }

    private static final Logger LOG = LoggerFactory.getLogger(Seeder.class);

    private final ResourceStore resourceStore;
    private final TransactionTemplate tx;
    private final RandomGenerator rng;
    private final Generated generated;
    private final String build;
    private final LevelShape.Ranges ranges;
    private final SpawnTable spawnTable;

    /** A seeder whose build doesn't know its git sha ({@link GameSeed#UNKNOWN_BUILD}). */
    public Seeder(ResourceStore resourceStore, TransactionTemplate tx, RandomGenerator rng, Generated generated) {
        this(resourceStore, tx, rng, generated, GameSeed.UNKNOWN_BUILD);
    }

    /**
     * {@code rng} draws the dive game's seed and its depth 0 ({@link Levels#make}); {@code build},
     * the git sha of this server, goes into the seed.
     */
    public Seeder(ResourceStore resourceStore, TransactionTemplate tx, RandomGenerator rng, Generated generated,
            String build) {
        this(resourceStore, tx, rng, generated, build, LevelShape.Ranges.FULL, SpawnTable.of(SpawnTable.DUNGEON));
    }

    /** As above, with depth 0's size and cell side drawn from {@code ranges} (#395) and its mobs and finds from {@code spawnTable} (#1507). */
    public Seeder(ResourceStore resourceStore, TransactionTemplate tx, RandomGenerator rng, Generated generated,
            String build, LevelShape.Ranges ranges, SpawnTable spawnTable) {
        this.spawnTable = spawnTable;
        this.ranges = ranges;
        this.resourceStore = resourceStore;
        this.tx = tx;
        this.rng = rng;
        this.generated = generated;
        this.build = build;
    }

    /** @return true if it seeded, false if the game already existed. */
    public boolean seed() {
        return !seedAreas().isEmpty();
    }

    /**
     * Seeds as {@link #seed()} does.
     *
     * @return the ids of the areas it created, empty if the games already existed
     */
    public List<String> seedAreas() {
        try {
            List<String> created = tx.execute(_ -> seedMissing());
            return created == null ? List.of() : created;
        } catch (DuplicateKeyException e) {
            // Another instance seeded between our exists() and insert; its transaction won.
            LOG.info("test game was seeded concurrently; nothing to do");
            return List.of();
        }
    }

    /** Each game on its own, so a deployed world gets the dive game without its test game being touched. */
    private List<String> seedMissing() {
        List<String> created = new ArrayList<>();
        if (!resourceStore.exists(WorldIds.GAME)) {
            fresh();
            created.add(WorldIds.AREA);
        }
        if (resourceStore.exists(WorldIds.DIVE_GAME)) {
            checkBuild(WorldIds.DIVE_GAME);
        } else {
            freshDive();
            created.add(WorldIds.DIVE_AREA);
        }
        return created;
    }

    /**
     * Warns when a stored game was made by another build: remaking it from its seed may give a
     * different game (docs/games.md, "Games"). Writes nothing.
     */
    private void checkBuild(String gameId) {
        resourceStore.get(gameId).filter(Game.class::isInstance).map(Game.class::cast)
                .filter(game -> game.seed() != null && !game.seed().sameBuild(build))
                .ifPresent(game -> LOG.warn("game {} was made by build {}, this is {}: remaking it from its seed {} may"
                        + " differ", gameId, game.seed().build(), build, game.seed().value()));
    }

    /**
     * The dive game's generated depth 0: game, area, stairs up (where the diver starts) and down,
     * the diver, the mobs, the walls and the finds. Stairs up at depth 0 lead nowhere, so {@code traverse}
     * refuses them. The game's seed is drawn first; its material patterns come from it, and their
     * draws go to the debug log only (a game has no log of its own; the seed replays them).
     */
    private void freshDive() {
        GameSeed seed = GameSeed.draw(rng, build);
        Game game = DiveGame.game(seed);
        if (LOG.isDebugEnabled()) {
            MaterialPatterns.draw(seed.value()).draws()
                    .forEach((name, draw) -> LOG.debug("game {} seed {}: {} {}", WorldIds.DIVE_GAME, seed, name, draw));
        }
        Levels.Level level = Levels.make(0, rng, ranges, spawnTable);
        Entity diver = DiveGame.diver(level).withId(WorldIds.DIVER);
        List<Inhabitant> mobs = IntStream.range(0, level.mobs().size())
                .mapToObj(index -> level.mobs().get(index).withId(WorldIds.diveMob(index))).toList();
        List<FilledStash> finds = level.finds().stream().map(find -> find.withId(Ids.newId(ResourceKind.ENTITY, rng)))
                .toList();
        create(WorldIds.DIVE_GAME, null, game);
        create(WorldIds.DIVE_AREA, WorldIds.DIVE_GAME,
                new Inhabitant((Creature) diver, List.of()).beginsWith(level.area(), mobs));
        List<Resource> children = new ArrayList<>();
        children.add(level.stairsUp(null, null).withId(WorldIds.DIVE_STAIRS_UP));
        children.add(level.stairsDown().withId(WorldIds.DIVE_STAIRS_DOWN));
        children.add(diver);
        mobs.forEach(mob -> children.add(mob.creature()));
        for (int i = 0; i < level.walls().size(); i++) {
            children.add(level.walls().get(i).withId(WorldIds.diveWall(i)));
        }
        children.addAll(level.cells());
        finds.forEach(find -> children.add(find.stash()));
        // One version bump of the area for all of them: a bump per child makes depth 0 slow to insert.
        resourceStore.applyChildren(WorldIds.DIVE_AREA, children, List.of(), null);
        mobs.forEach(mob -> mob.storeItems(resourceStore));
        finds.forEach(find -> find.storeItems(resourceStore));
        generated.made(WorldIds.DIVE_AREA, level);
        LOG.info("seeded dive game {} with {} walls", WorldIds.DIVE_GAME, level.walls().size());
    }

    /** Versions after: game 2, area 10, the orbiter 2, the rest 1 (creating a child bumps its parent). */
    private void fresh() {
        create(WorldIds.GAME, null, TestArea.game());
        create(WorldIds.AREA, WorldIds.GAME, TestArea.area());
        create(WorldIds.PILLAR, WorldIds.AREA, TestArea.pillar());
        create(WorldIds.ORBITER, WorldIds.AREA, TestArea.orbiter());
        create(WorldIds.PEBBLES, WorldIds.ORBITER, TestArea.pebbles());
        create(WorldIds.MOUSE_1, WorldIds.AREA, TestArea.mouse(0));
        create(WorldIds.MOUSE_2, WorldIds.AREA, TestArea.mouse(1));
        create(WorldIds.MOUSE_3, WorldIds.AREA, TestArea.mouse(2));
        List<Entity> walls = TestArea.walls();
        for (int i = 0; i < walls.size(); i++) {
            create(WorldIds.WALLS.get(i), WorldIds.AREA, walls.get(i));
        }
        LOG.info("seeded test game {}", WorldIds.GAME);
    }

    private void create(String id, String parent, Resource resource) {
        resourceStore.create(resource.withId(id), parent);
    }
}
