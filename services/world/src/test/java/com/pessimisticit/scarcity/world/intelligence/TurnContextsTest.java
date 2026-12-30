package com.pessimisticit.scarcity.world.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** What an intelligence service is told of a turn (docs/actions.md, "Intelligence services"). */
class TurnContextsTest {

    private static final URI BASE_URL = URI.create("http://microbe:8080");
    private static final Factions ARENA = new Factions(Map.of("goblin", new Faction(List.of("beast"))));
    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String MOUSE = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final String NEAR = "entity:00000000-0000-4000-8000-0000000000a2";
    private static final String FAR = "entity:00000000-0000-4000-8000-0000000000a3";
    private static final String WALL = "entity:00000000-0000-4000-8000-0000000000a4";
    private static final String BLOOD = "entity:00000000-0000-4000-8000-0000000000a6";

    /** Floor at x 0..1 and wall at x 1..2; the mouse at (0.5, 0.5), a mouse and blood beside it, a mouse 10 m off. */
    private final List<Cell> cells = cells();
    private final Cell floor = cells.stream().filter(cell -> cell.kind() == Cell.Kind.FLOOR).findFirst().orElseThrow();
    private final Cell wallCell =
            cells.stream().filter(cell -> cell.kind() == Cell.Kind.WALL).findFirst().orElseThrow();
    private final AreaSnapshot snapshot = snapshot();

    @Test
    void aShortRangeHoldsTheCellItIsInAndWhatIsBesideIt() {
        TurnRequest request =
                new TurnContexts(service(0.2), AreaMemories.none()).of(snapshot, MOUSE, 3.0).orElseThrow();
        assertThat(request.cells()).extracting(Cell::id).containsExactly(floor.id());
        // The wall cell is 0.5 m off: neither it nor its wall is in range.
        assertThat(request.entities()).extracting(Entity::id).containsExactly(NEAR);
        assertThat(request.self().id()).isEqualTo(MOUSE);
        assertThat(request.since()).isEqualTo(3.0);
        assertThat(request.range()).isEqualTo(0.2);
        assertThat(request.area()).isEqualTo(AREA);
        assertThat(request.factions()).isEqualTo(ARENA);
    }

    @Test
    void aWallIsInRangeWithItsCellWhereverItsCentreIs() {
        TurnRequest request =
                new TurnContexts(service(1.0), AreaMemories.none()).of(snapshot, MOUSE, 3.0).orElseThrow();
        assertThat(request.cells()).extracting(Cell::id).containsExactlyInAnyOrder(floor.id(), wallCell.id());
        assertThat(request.entities()).extracting(Entity::id).containsExactlyInAnyOrder(NEAR, WALL);
    }

    @Test
    void inAnAdvanceAnEntityItMadeIsSentWithItsIdAndFirstVersion() {
        // As an advance holds the area: the mouse a den just made has no id or version on it.
        Map<String, Entity> entities = new TreeMap<>();
        snapshot.entities().forEach(entity -> entities.put(entity.id(), entity));
        String made = "entity:00000000-0000-4000-8000-0000000000a5";
        entities.put(made, mouse(new Position(0.55, 0.5)));
        Map<String, Cell> byId = new TreeMap<>(snapshot.cells());
        AreaView view = AreaView.of(AREA, snapshot.area(), entities, byId);

        TurnRequest request = new TurnContexts(service(0.2), AreaMemories.none()).of(view, MOUSE, 3.0).orElseThrow();
        assertThat(request.entities()).extracting(Entity::id).containsExactlyInAnyOrder(NEAR, made);
        Entity seen = request.entities().stream().filter(entity -> entity.id().equals(made)).findFirst().orElseThrow();
        assertThat(seen.version()).isEqualTo(TurnContexts.FIRST_VERSION);

        TurnRequest own = new TurnContexts(service(0.2), AreaMemories.none()).of(view, made, 3.0).orElseThrow();
        assertThat(own.self().id()).isEqualTo(made);
        assertThat(own.version()).isEqualTo(TurnContexts.FIRST_VERSION);
        assertThat(own.entities()).extracting(Entity::id).containsExactlyInAnyOrder(MOUSE, NEAR);
    }

    @Test
    void whatItCarriesIsSentAndNothingOfWhatOthersDo() {
        Item own = ItemPrototypes.standard().get("rock").withId("item:00000000-0000-4000-8000-0000000000d1")
                .withVersion(1);
        Item others = ItemPrototypes.standard().get("dart").withId("item:00000000-0000-4000-8000-0000000000d2")
                .withVersion(1);
        AreaSnapshot carrying = new AreaSnapshot(snapshot.area(), snapshot.entities(),
                new TreeMap<>(Map.of(MOUSE, List.of(own), NEAR, List.of(others))), Map.of(),
                new TreeMap<>(snapshot.cells()), ARENA);
        TurnContexts turnContexts = new TurnContexts(service(8.0), AreaMemories.none());
        assertThat(turnContexts.of(carrying, MOUSE, 3.0).orElseThrow().items()).containsExactly(own);
        assertThat(turnContexts.of(carrying.view(), MOUSE, 3.0).orElseThrow().items()).as("in an advance")
                .containsExactly(own);
        assertThat(turnContexts.of(snapshot, MOUSE, 3.0).orElseThrow().items()).isEmpty();
    }

    @Test
    void anOverlappingEntityIsSentOnlyToAServiceThatAsksForIt() {
        // The blood beside the mouse is in range of both; the tests above don't see it.
        IntelligenceProperties.Service overlapping = new IntelligenceProperties.Service(BASE_URL, 0.2, true);
        TurnRequest request = new TurnContexts(overlapping, AreaMemories.none()).of(snapshot, MOUSE, 3.0).orElseThrow();
        assertThat(request.entities()).extracting(Entity::id).containsExactlyInAnyOrder(NEAR, BLOOD);
    }

    @Test
    void stairsInSightAndTheAreasPassageAreSentToEveryService() {
        String inSight = "entity:00000000-0000-4000-8000-0000000000c6";
        String behindTheWall = "entity:00000000-0000-4000-8000-0000000000c7";
        AreaSnapshot stairs = with(
                stored(Prototypes.standard().get("stairs-down").withPosition(new Position(0.5, 3.5)), inSight),
                stored(Prototypes.standard().get("stairs-up").withPosition(new Position(3.5, 0.5)), behindTheWall));
        Map<String, Entity> entities = new TreeMap<>();
        stairs.entities().forEach(entity -> entities.put(entity.id(), entity));
        AreaView view = AreaView.of(AREA, stairs.area().withPassage(0.4), entities, new TreeMap<>(stairs.cells()));

        TurnRequest request = new TurnContexts(service(8.0), AreaMemories.none()).of(view, MOUSE, 3.0).orElseThrow();
        assertThat(request.entities()).extracting(Entity::id).contains(inSight).doesNotContain(behindTheWall);
        assertThat(request.passage()).isEqualTo(0.4);
    }

    @Test
    void whatIsBehindAWallIsNotSentButTheWallAndCellsAre() {
        // Beyond the wall cell at x 1..2, in range and within the mouse's vision.
        String hidden = "entity:00000000-0000-4000-8000-0000000000a7";
        List<Entity> entities = new ArrayList<>(snapshot.entities());
        entities.add(stored(mouse(new Position(2.5, 0.5)), hidden));
        AreaSnapshot walled = new AreaSnapshot(snapshot.area(), entities, new TreeMap<>(), Map.of(),
                new TreeMap<>(snapshot.cells()), ARENA);
        TurnRequest request = new TurnContexts(service(8.0), AreaMemories.none()).of(walled, MOUSE, 3.0).orElseThrow();
        assertThat(request.entities()).extracting(Entity::id).containsExactlyInAnyOrder(NEAR, WALL);
        assertThat(request.cells()).hasSize(2);
    }

    @Test
    void aWallWithNoCellHidesWhatIsBehindItButNotItself() {
        String bare = "entity:00000000-0000-4000-8000-0000000000a7";
        String hidden = "entity:00000000-0000-4000-8000-0000000000a8";
        List<Entity> entities = new ArrayList<>(snapshot.entities());
        entities.add(stored(Materials.standard().get("granite")
                .wall(List.of(new Position(-3.0, -2.0), new Position(-2.0, -2.0),
                new Position(-2.0, 3.0), new Position(-3.0, 3.0))), bare));
        entities.add(stored(mouse(new Position(-4.0, 0.5)), hidden));
        AreaSnapshot walled = new AreaSnapshot(snapshot.area(), entities, new TreeMap<>(), Map.of(),
                new TreeMap<>(snapshot.cells()), ARENA);
        TurnRequest request = new TurnContexts(service(8.0), AreaMemories.none()).of(walled, MOUSE, 3.0).orElseThrow();
        assertThat(request.entities()).extracting(Entity::id).containsExactlyInAnyOrder(NEAR, WALL, bare);
    }

    @Test
    void aServicesRangeStillLimitsAFarSightedMob() {
        // FAR is 10 m off, level with the wall, so look the other way: 5 m up, no wall between.
        String above = "entity:00000000-0000-4000-8000-0000000000a7";
        List<Entity> entities = new ArrayList<>(snapshot.entities());
        entities.add(stored(mouse(new Position(0.5, 5.5)), above));
        AreaSnapshot open = new AreaSnapshot(snapshot.area(), entities, new TreeMap<>(), Map.of(),
                new TreeMap<>(snapshot.cells()), ARENA);
        assertThat(new TurnContexts(service(8.0), AreaMemories.none()).of(open, MOUSE, 3.0).orElseThrow().entities())
                .extracting(Entity::id).contains(above);
        assertThat(new TurnContexts(service(4.0), AreaMemories.none()).of(open, MOUSE, 3.0).orElseThrow().entities())
                .extracting(Entity::id).doesNotContain(above);
    }

    @Test
    void whomItIsHostileToIsRememberedOnceOutOfSight() {
        String goblin = "entity:00000000-0000-4000-8000-0000000000b1";
        String dog = "entity:00000000-0000-4000-8000-0000000000b2";
        Entity self = stored(Prototypes.standard().get("goblin").withPosition(new Position(0.5, 5.5)), goblin);
        Position inSight = new Position(3.5, 5.5);
        Memory seen = new TurnContexts(service(8.0), AreaMemories.none()).of(with(self,
                stored(Prototypes.standard().get("wild-dog").withPosition(inSight), dog)), goblin, 3.0).orElseThrow()
                .memory();
        assertThat(seen.lastSeen()).as("the dog, not the mice").containsExactly(new LastSeen(dog, inSight, 3.0));

        // It has gone out of range, and the goblin round a corner: the place is remembered as it was.
        Entity below = stored(Prototypes.standard().get("goblin").withPosition(new Position(0.5, 14.5)), goblin);
        assertThat(new TurnContexts(service(8.0), remembering(goblin, seen)).of(with(below), goblin,
                9.0).orElseThrow().memory()).isEqualTo(seen);
        // It sees the place from where it was, and the dog isn't there: it still means to look.
        assertThat(new TurnContexts(service(8.0), remembering(goblin, seen))
                .of(with(self), goblin, 9.0)
                .orElseThrow()
                .memory())
                .isEqualTo(seen);
        // It has been there.
        Entity there = stored(Prototypes.standard().get("goblin").withPosition(new Position(3.0, 5.5)), goblin);
        assertThat(new TurnContexts(service(8.0), remembering(goblin, seen)).of(with(there), goblin,
                9.0).orElseThrow().memory())
                .isEqualTo(Memory.NONE);
    }

    private static AreaMemories remembering(String mob, Memory memory) {
        return new AreaMemories(Map.of(mob, memory), _ -> Set.of());
    }

    @Test
    void aMobIsSentTheCellsItSeesOrHasSeen() {
        // The mouse beyond the wall cell, against its far side: the floor cell at x 0..1 is behind the wall.
        String mouse = "entity:00000000-0000-4000-8000-0000000000b3";
        AreaSnapshot beyond = with(stored(mouse(new Position(2.5, 0.5)), mouse));
        AreaMemories memories = AreaMemories.none();
        TurnRequest first = new TurnContexts(service(8.0), memories).of(beyond, mouse, 3.0).orElseThrow();
        assertThat(first.cells()).extracting(Cell::id).containsExactly(wallCell.id());
        assertThat(first.entities()).extracting(Entity::id).as("the wall goes with its cell").contains(WALL);

        // From the other side it sees the floor cell, and still knows it once it is back.
        AreaSnapshot inside = with(stored(mouse(new Position(0.5, 0.2)), mouse));
        memories.learn(new TurnContexts(service(8.0), memories).of(inside, mouse, 4.0).orElseThrow(), null);
        assertThat(new TurnContexts(service(8.0), memories).of(beyond, mouse, 5.0).orElseThrow().cells())
                .extracting(Cell::id).containsExactlyInAnyOrder(floor.id(), wallCell.id());
    }

    @Test
    void theWallBetweenAMobAndOneItPerceivesIsSentThoughItDoesNotSeeIt() {
        // It sees 0.6 m, less far than the wall, but feels a big one that all but touches it through the wall.
        String mouse = "entity:00000000-0000-4000-8000-0000000000b3";
        String big = "entity:00000000-0000-4000-8000-0000000000b4";
        Entity blind = stored(mouse(new Position(0.3, 0.5)).withVision(0.6), mouse);
        Entity feltThrough = stored(mouse(new Position(3.0, 0.5)).withRadius(2.6), big);
        TurnRequest request = new TurnContexts(service(8.0), AreaMemories.none())
                .of(with(blind, feltThrough), mouse, 3.0)
                .orElseThrow();
        assertThat(request.entities()).extracting(Entity::id).contains(big, WALL);
    }

    @Test
    void aMobIsNotSentAWallItHasNotSeen() {
        String mouse = "entity:00000000-0000-4000-8000-0000000000b3";
        Entity blind = stored(mouse(new Position(2.5, 0.5)).withVision(0.1), mouse);
        TurnRequest request =
                new TurnContexts(service(8.0), AreaMemories.none()).of(with(blind), mouse, 3.0).orElseThrow();
        assertThat(request.cells()).isEmpty();
        assertThat(request.entities()).extracting(Entity::id).doesNotContain(WALL);
    }

    private AreaSnapshot with(Entity... more) {
        List<Entity> entities = new ArrayList<>(snapshot.entities());
        entities.addAll(List.of(more));
        return new AreaSnapshot(snapshot.area(), entities, new TreeMap<>(), Map.of(),
                new TreeMap<>(snapshot.cells()), ARENA);
    }

    @Test
    void anEntityThatIsGoneHasNoTurn() {
        assertThat(new TurnContexts(service(1.0), AreaMemories.none()).of(snapshot,
                "entity:00000000-0000-4000-8000-0000000000ff", 3.0)).isEmpty();
    }

    /** A service that isn't sent overlapping entities, the default. */
    private static IntelligenceProperties.Service service(double range) {
        return new IntelligenceProperties.Service(BASE_URL, range, false);
    }

    private AreaSnapshot snapshot() {
        List<Entity> entities = List.of(
                stored(mouse(new Position(0.5, 0.5)), MOUSE),
                stored(mouse(new Position(0.6, 0.5)), NEAR),
                stored(mouse(new Position(10.5, 0.5)), FAR),
                stored(Prototypes.standard().get("blood").withPosition(new Position(0.55, 0.5)), BLOOD),
                stored(Materials.standard().get("granite").wall(wallCell), WALL));
        Map<String, Cell> byId = new TreeMap<>();
        cells.forEach(cell -> byId.put(cell.id(), cell));
        Area area = (Area) new Area("test", 3.0).withId(AREA);
        return new AreaSnapshot(area, entities, new TreeMap<>(), Map.of(), new TreeMap<>(byId), ARENA);
    }

    private static Entity stored(Entity entity, String id) {
        return (Entity) entity.withId(id).withVersion(1);
    }

    private static Entity mouse(Position at) {
        return Prototypes.standard().get("mouse").withPosition(at);
    }

    private static List<Cell> cells() {
        Random rng = new Random(1);
        CellMesh mesh = CellMesh.generate(List.of(
                new CellMesh.Piece(List.of(new Position(0, 0), new Position(1, 0), new Position(1, 1),
                        new Position(0, 1)), true),
                new CellMesh.Piece(List.of(new Position(1, 0), new Position(2, 0), new Position(2, 1),
                        new Position(1, 1)), false)),
                () -> ResourceKind.CELL.newId(rng));
        return mesh.cells().stream().map(cell -> (Cell) cell.withVersion(1)).toList();
    }
}
