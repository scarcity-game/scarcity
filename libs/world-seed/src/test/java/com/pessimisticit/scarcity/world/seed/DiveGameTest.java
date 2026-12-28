package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityKind;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.MaterialPatterns;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Stash;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DiveGameTest extends DbTest {

    @Test
    void depthZeroHasStairsMobsAndTheDiver() {
        assertThat(seeder().seed()).isTrue();

        assertThat(get(WorldIds.DIVE_GAME).children()).containsExactly(WorldIds.DIVE_AREA);
        Game game =
                (Game) get(WorldIds.DIVE_GAME);
        assertThat(game.seed()).as("made from a seed, by this build").isNotNull();
        assertThat(game.seed().build()).isEqualTo("unknown");
        assertThat(game.materialPatterns()).as("a pattern per material, from the seed")
                .isEqualTo(MaterialPatterns.drawn(game.seed().value()).patterns());
        String material = ((Entity) get(WorldIds.DIVE_WALLS.id(0))).material();
        assertThat(Materials.standard().get(material).name()).as("the walls' drawn material").isEqualTo(material);
        List<String> children = get(WorldIds.DIVE_AREA).children();
        assertThat(children).startsWith(WorldIds.DIVE_STAIRS_UP, WorldIds.DIVE_STAIRS_DOWN, WorldIds.DIVER,
                WorldIds.DIVE_MOBS.id(0));
        List<Entity> mobs = children.stream().filter(id -> id.startsWith("entity:")).map(id -> (Entity) get(id))
                .filter(entity -> entity.entityKind() == EntityKind.MOB).toList();
        assertThat(mobs).extracting(Entity::id).as("right after the diver")
                .isEqualTo(children.subList(3, 3 + mobs.size()))
                .isEqualTo(IntStream.range(0, mobs.size()).mapToObj(WorldIds.DIVE_MOBS::id).toList());
        List<String> walls = children.subList(3 + mobs.size(), children.size()).stream()
                .filter(id -> id.startsWith("entity:"))
                .filter(id -> !(get(id) instanceof Stash) && !(get(id) instanceof Stairs)
                        && !(get(id) instanceof Scenery))
                .toList();
        assertThat(walls).as("generated walls, a few dozen").hasSizeGreaterThan(4)
                .isEqualTo(IntStream.range(0, walls.size()).mapToObj(WorldIds.DIVE_WALLS::id).toList());
        assertThat(walls).allSatisfy(id -> assertThat(((Entity) get(id)).prototype()).isEqualTo("wall"));
        List<String> cells = children.stream().filter(id -> id.startsWith("cell:")).toList();
        assertThat(cells).as("the layout's cells, floor and wall (#353)").hasSizeGreaterThan(walls.size())
                .allSatisfy(id -> assertThat(get(id)).isInstanceOf(Cell.class));
        List<String> finds = children.stream().filter(id -> get(id) instanceof Stash).toList();
        assertThat(finds).as("the finds on its floor (#1627)").isNotEmpty()
                .allSatisfy(id -> assertThat(get(id).children())
                        .hasSize(1)
                        .allMatch(item -> get(item) instanceof Item));
        List<String> moreStairs = children.stream().skip(3).filter(id -> get(id) instanceof Stairs).toList();
        assertThat(moreStairs).as("two to five down").hasSizeBetween(1, 4)
                .allSatisfy(id -> assertThat(((Stairs) get(id)).unmade()).isTrue());
        long scenery = children.stream().filter(id -> get(id) instanceof Scenery).count();
        assertThat(scenery).isPositive();
        assertThat(children).as("entities and cells, nothing else")
                .hasSize(3 + moreStairs.size() + mobs.size() + walls.size() + cells.size() + finds.size()
                        + (int) scenery);
        assertThat(generated).as("its log begins with how it was made").containsExactly(WorldIds.DIVE_AREA);
        assertThat(((Entity) get(WorldIds.DIVER)).position()).as("on the stairs up")
                .isEqualTo(((Entity) get(WorldIds.DIVE_STAIRS_UP)).position());
        Area area = (Area) get(WorldIds.DIVE_AREA);
        assertThat(area.depth()).isZero();
        assertThat(area.time()).isZero();
        assertThat(area.activeEntity().entity()).isEqualTo(WorldIds.DIVER);
        assertThat(area.pending()).extracting(turn -> turn.entity()).containsExactlyElementsOf(
                mobs.stream().map(Entity::id).toList());

        assertThat(get(WorldIds.DIVE_STAIRS_UP)).isInstanceOf(Stairs.class);
        assertThat(((Stairs) get(WorldIds.DIVE_STAIRS_DOWN)).to()).isNull();
        assertThat(mobs).as("each played by the intelligence its species names, wearing what it holds")
                .allSatisfy(mob -> {
                    assertThat(mob.controller()).isEqualTo(Prototypes.standard().get(mob.prototype()).controller());
                    List<Item> items = get(mob.id()).children().stream().map(id -> (Item) get(id)).toList();
                    assertThat(((Creature) mob).wearing())
                            .hasSize((int) items.stream().filter(Item::equipped).count());
                });
        Entity diver = (Entity) get(WorldIds.DIVER);
        assertThat(diver.entityKind()).isEqualTo(EntityKind.NPC);
        assertThat(diver.controller()).isEqualTo(new Controller.Service("diver"));
        assertThat(diver.actions()).contains("step", "traverse");
    }

    @Test
    void aStoredMapThatNoLongerFitsTheCatalogueIsRemadeFromTheSeedOnRead() {
        seeder().seed();
        JDBC.update("UPDATE resources SET state = jsonb_set(state, '{materialPatterns}',"
                + " '{\"adamant\": \"ashlar\", \"oak\": \"ashlar\"}') WHERE id = ?", WorldIds.DIVE_GAME);

        Game game =
                (Game) get(WorldIds.DIVE_GAME);

        assertThat(game.remade()).isTrue();
        assertThat(game.materialPatterns())
                .isEqualTo(MaterialPatterns.drawn(game.seed().value()).patterns());
        assertThat(seeder().seed()).as("seeding again reads it and writes nothing").isFalse();
    }

    @Test
    void theTestGameIsSeededWithItsMice() {
        seeder().seed();

        assertThat(get(WorldIds.AREA).children()).containsExactly(WorldIds.PILLAR, WorldIds.ORBITER,
                WorldIds.MOUSE_1, WorldIds.MOUSE_2, WorldIds.MOUSE_3, WorldIds.WALLS.get(0), WorldIds.WALLS.get(1),
                WorldIds.WALLS.get(2), WorldIds.WALLS.get(3));
        assertThat(version(WorldIds.AREA)).isEqualTo(10);
        assertThat(((Entity) get(WorldIds.ORBITER)).controller()).isEqualTo(new Controller.Service("orbital"));
    }

    @Test
    void aWorldWithOnlyTheTestGameGetsTheDiveGame() {
        resourceStore.create(TestArea.standard().game().withId(WorldIds.GAME), null);
        resourceStore.create(TestArea.standard().area().withId(WorldIds.AREA), WorldIds.GAME);

        assertThat(seeder().seed()).isTrue();

        assertThat(resourceStore.exists(WorldIds.DIVER)).isTrue();
        assertThat(get(WorldIds.AREA).children()).isEmpty();
        assertThat(seeder().seed()).isFalse();
    }

    @Test
    void everyLevelHasStairsUpStairsDownAndMobs() {
        for (int depth : List.of(1, 2, 7)) {
            Levels.Level level = Levels.mainDungeon().make(depth, new SplittableRandom(depth));
            assertThat(level.area().depth()).isEqualTo(depth);
            Stairs down = (Stairs) level.stairsDown().getFirst();
            assertThat(down.to()).isNull();
            assertThat(down.leadsDown()).isTrue();
            assertThat(((Stairs) level.stairsUp().getFirst()).leadsDown()).isFalse();
            assertThat(down.position()).isNotEqualTo(level.stairsUp().getFirst().position());
            assertThat(level.mobs()).isNotEmpty();
        }
    }
}
