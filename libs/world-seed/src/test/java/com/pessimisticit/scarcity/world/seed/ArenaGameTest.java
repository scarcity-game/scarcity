package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Behaviour;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.rules.Spawn;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ArenaGameTest {

    private static final String SUB = "0b5c8a5e-3f0e-4c4e-9a0a-8f1f6f1f2f3f";
    private static final Owner OWNER = new Owner(SUB, "alice");

    private static ArenaGame.Options options(String json) {
        return WorldJson.MODEL.fromJson(json, ArenaGame.Options.class);
    }

    private static ArenaGame.Arena make(long seed) {
        return new ArenaGame(Characters.standard()).make(options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":2},"
                + "{\"prototype\":\"wild-dog\",\"count\":1}]}"), OWNER, new SplittableRandom(seed),
                "abc123");
    }

    @Test
    void theDensSpawnTheirPrototype() {
        ArenaGame.Arena arena = make(1);
        assertThat(arena.dens()).hasSize(3);
        List<String> spawned = new ArrayList<>();
        for (Entity den : arena.dens()) {
            assertThat(den.prototype()).isEqualTo("den");
            Spawn.Params spawn = WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(
                    ((Behaviour.Repeat) den.behaviour()).actionSpec().params()), Spawn.Params.class);
            assertThat(spawn.cap()).isEqualTo(ArenaGame.DEN_CAP);
            spawned.add(spawn.choices().get(0).prototype());
        }
        assertThat(spawned).containsExactly("goblin", "goblin", "wild-dog");
    }

    @Test
    void thePlayerCanTryOnTheRackBesideThem() {
        ArenaGame.Arena arena = make(1);
        Entity stash = arena.rack().stash();
        assertThat(stash).isInstanceOf(Stash.class);
        assertThat(stash.position()).isEqualTo(ArenaRack.SPOT);
        assertThat(arena.rack().items()).extracting(Item::prototype).containsExactlyElementsOf(ArenaRack.ITEMS);
        double total = arena.rack().items().stream().mapToDouble(Item::mass).sum();
        assertThat(stash.mass()).isEqualTo(total);
        assertThat(stash.radius()).isEqualTo(Stash.radiusFor(total));
        Creature player = arena.character().player();
        assertThat(arena.rack().items()).allMatch(item -> player.fits(item.slots()));
        assertThat(make(1).rack()).as("the same seed makes the same rack").isEqualTo(arena.rack());
    }

    @Test
    void theDensStandApartInTheRoom() {
        ArenaGame.Options eight = options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":4},"
                + "{\"prototype\":\"wild-dog\",\"count\":4}]}");
        double reach = ArenaGame.denReach(eight.creatures().cellSide());
        for (long seed = 0; seed < 200; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            List<Position> spots = Stream.concat(Stream.of(ArenaGame.MIDDLE),
                    eight.placeDens(reach, new Chance(rng), rng).stream().map(Entity::position)).toList();
            for (int i = 0; i < spots.size(); i++) {
                Position spot = spots.get(i);
                Position middle = ArenaGame.MIDDLE;
                assertThat(Math.hypot(spot.x() - middle.x(), spot.y() - middle.y())).isLessThanOrEqualTo(reach);
                for (int j = 0; j < i; j++) {
                    Position otherSpot = spots.get(j);
                    assertThat(Math.hypot(spot.x() - otherSpot.x(), spot.y() - otherSpot.y()))
                            .isGreaterThanOrEqualTo(ArenaGame.DEN_SPACING);
                }
            }
        }
    }

    @Test
    void theRoomIsHexagons() {
        ArenaGame.Arena arena = make(3);
        assertThat(arena.generation()).containsEntry("profile", "arena")
                .containsEntry("room", Map.of("shape", "regular", "sides", ArenaGame.SIDES,
                        "radius", ArenaGame.RADIUS, "middle", ArenaGame.MIDDLE,
                        "cellSide", CreatureSet.DEFAULT_CELL_SIDE))
                .containsKeys("tessellation", "generator");
        assertThat(((Map<?, ?>) arena.generation().get("tessellation")).get("type")).isEqualTo("hexagons");
        assertThat(((Map<?, ?>) arena.generation().get("generator")).get("type")).isEqualTo("open");
    }

    @Test
    void theBiggestDenPrototypeSetsTheCellsAndEveryMobFitsOne() {
        ArenaGame.Options options = options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":1},"
                + "{\"prototype\":\"ancient-dragon\",\"count\":1}]}");
        double cellSide = options.creatures().cellSide();
        double dragon = Prototypes.standard().get("ancient-dragon").radius();
        assertThat(cellSide).isEqualTo(WorldGen.cellSize(dragon * (1 + 3 * Draws.VARIATION)));
        assertThat(2 * dragon * (1 + 3 * Draws.VARIATION)).isLessThanOrEqualTo(cellSide * WorldGen.FILL + 1e-12);
        ArenaGame.Arena arena = new ArenaGame(Characters.standard())
                .make(options, OWNER, new SplittableRandom(1), "abc123");
        assertThat(((Map<?, ?>) arena.generation().get("room")).get("cellSide")).isEqualTo(cellSide);
        assertThat(ArenaGame.denReach(cellSide)).isPositive();
    }

    @Test
    void anArenaOfSmallCreaturesKeepsTheDefaultCellSide() {
        assertThat(options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":1}]}").creatures().cellSide())
                .isEqualTo(CreatureSet.DEFAULT_CELL_SIDE);
    }

    @Test
    void theRoomIsFloorInsideARingOfBedrockWalls() {
        ArenaGame.Arena arena = make(4);
        List<Cell> floor = arena.cells().stream().filter(cell -> cell.kind() == Cell.Kind.FLOOR).toList();
        List<Cell> wallCells = arena.cells().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).toList();
        assertThat(arena.cells()).allMatch(cell -> cell.id().startsWith("cell:"));
        assertThat(floor.size()).isGreaterThan(2 * wallCells.size());
        assertThat(arena.walls()).hasSize(wallCells.size()).allMatch(wall -> "bedrock wall".equals(wall.name()));
        Position middle = ArenaGame.MIDDLE;
        assertThat(wallCells).allMatch(cell -> Math.hypot(
                cell.position().x() - middle.x(), cell.position().y() - middle.y())
                > ArenaGame.INRADIUS - 2 * options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":2},"
                + "{\"prototype\":\"wild-dog\",\"count\":1}]}").creatures().cellSide());
    }

    @Test
    void everyDenAndThePlayerStandOnFloorClearOfTheWalls() {
        for (long seed = 0; seed < 5; seed++) {
            ArenaGame.Arena arena = new ArenaGame(Characters.standard()).make(
                    options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":4},"
                            + "{\"prototype\":\"wild-dog\",\"count\":4}]}"),
                    OWNER, new SplittableRandom(seed), "abc123");
            List<Cell> wallCells = arena.cells().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).toList();
            for (Entity e : Stream.concat(Stream.<Entity>of(arena.character().player()), arena.dens().stream())
                    .toList()) {
                Position position = e.position();
                assertThat(wallCells).as("seed %d", seed).allMatch(cell -> cell.polygon().stream()
                        .allMatch(vertex -> Math.hypot(vertex.x() - position.x(), vertex.y() - position.y())
                                >= ArenaGame.DEN_MARGIN));
            }
        }
    }

    @Test
    void theUserPlaysTheDefaultCharacterInTheMiddleAndIsUp() {
        ArenaGame.Arena arena = make(1);
        Player player = arena.character().player();
        assertThat(player.prototype()).isEqualTo("human");
        assertThat(player.characterClass()).isEqualTo("fighter");
        assertThat(player.background()).isEqualTo("adventurer");
        assertThat(player.name()).isEqualTo(OWNER.username());
        assertThat(player.controller()).isEqualTo(new Controller.User(SUB));
        assertThat(player.position()).isEqualTo(ArenaGame.MIDDLE);
        assertThat(player.damageable()).isTrue();
        assertThat(player.overlap()).isFalse();
        assertThat(arena.character().items()).isNotEmpty().allMatch(item -> item.id().startsWith("item:"));
        assertThat(arena.area().activeEntity().entity()).isEqualTo(player.id());
        assertThat(arena.area().pending()).isEmpty();
        assertThat(arena.generation()).extracting("options").extracting("character")
                .isEqualTo(new CharacterChoice("human", "fighter", "adventurer"));
    }

    @Test
    void theFightingFactionsAreHostileToEachOtherNotToThePlayer() {
        Map<String, Faction> factions = make(1).game().factions().byName();
        assertThat(factions).containsOnlyKeys("goblin", "beast");
        assertThat(factions.get("goblin").hostileTo()).containsExactly("beast");
        assertThat(factions.get("beast").hostileTo()).containsExactly("goblin");
        assertThat(factions.values()).noneMatch(faction -> faction.hostileTo().contains(Factions.PLAYER));
    }

    @Test
    void theUserWhoMadeTheArenaOwnsIt() {
        assertThat(make(1).game().owner()).isEqualTo(OWNER);
    }

    @Test
    void everyResourceHasANewId() {
        ArenaGame.Arena firstArena = make(1);
        ArenaGame.Arena secondArena = make(2);
        assertThat(firstArena.game().id()).startsWith("game:")
                .isNotEqualTo(secondArena.game().id())
                .isNotEqualTo(WorldIds.GAME);
        assertThat(firstArena.area().id()).startsWith("area:").isNotEqualTo(secondArena.area().id());
        List<String> ids = Stream
                .of(List.<Entity>of(firstArena.character().player()), firstArena.dens(), firstArena.walls())
                .flatMap(List::stream)
                .map(Entity::id).toList();
        assertThat(ids).hasSize(1 + 3 + firstArena.walls().size())
                .doesNotHaveDuplicates()
                .allMatch(id -> id.startsWith("entity:"));
        assertThat(firstArena.game().seed().build()).isEqualTo("abc123");
    }

    @Test
    void everyArenaMobFights() {
        assertThat(ArenaGame.MOBS).allMatch(prototype -> Prototypes.standard().get(prototype).actions()
                .contains("strike"));
    }

    @Test
    void badOptionsAreRefused() {
        assertThatThrownBy(() -> options("{\"dens\":[]}")).hasMessageContaining("at least one");
        assertThatThrownBy(() -> options("{\"dens\":[{\"prototype\":\"pillar\",\"count\":1}]}"))
                .hasMessageContaining("not an arena mob");
        assertThatThrownBy(() -> options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":0}]}"))
                .hasMessageContaining("count");
        assertThatThrownBy(() -> options("{\"dens\":[{\"prototype\":\"goblin\",\"count\":1},"
                + "{\"prototype\":\"goblin\",\"count\":1}]}")).hasMessageContaining("twice");
        assertThatThrownBy(() -> options("{}")).isInstanceOf(WorldJsonException.class);
        assertThatThrownBy(() -> options("{\"dens\":[],\"extra\":1}")).isInstanceOf(WorldJsonException.class);
    }
}
