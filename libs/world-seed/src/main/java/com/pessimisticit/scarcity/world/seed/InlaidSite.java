package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.Patch;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Scenery;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A part of an area of another tiling than its cave: an {@link AltarSite} or a {@link FortressSite}. It has its own
 * floor, an altar in its {@code middle}, guards and furnishings.
 */
sealed interface InlaidSite permits AltarSite, FortressSite {

    /** What its cells are floored with: the area's own floor is none of it. */
    Floor FLOOR = Floor.FLAGSTONE;

    /** Where it is. */
    Patch patch();

    /** Where its altar is. */
    Position middle();

    /** Whether every one of {@code arrivals} is at least {@code clear} metres from where its guards stand. */
    boolean apart(List<Position> arrivals, double clear);

    /** The guards of {@code population}, made and put where they stand. */
    List<Inhabitant> post(Population population, RandomGenerator rng);

    /** Whether no find lies at {@code position}. */
    boolean findsKeptOut(Position position);

    /** The walls of {@code layout}: of {@code material}, but those on the area's edge of {@code edge}. */
    default List<Entity> walls(Layout layout, Material material, Material edge) {
        return layout.cellWalls(material, edge);
    }

    static double altarRadius() {
        return Scenery.of(Scenery.ALTAR).radius();
    }

    /** Whether a mark of {@code radius} at {@code position} would lie partly under the altar. */
    default boolean covered(Position position, double radius) {
        return position.distanceTo(middle()) < altarRadius() + radius;
    }

    /** The solid cell {@code cell} of the area as this has it. */
    default Cell built(Cell cell) {
        return cell;
    }

    /** {@code layout} with its floor cells floored with {@link #FLOOR}, its others {@link #built}. */
    default Layout paved(Layout layout) {
        List<Cell> cells = layout.cells().stream().map(this::paved).toList();
        return new Layout(layout.walls(), cells, layout.outer(), layout.openCells(), layout.ups(), layout.downs(),
                layout.spawns());
    }

    private Cell paved(Cell cell) {
        if (!cell.kind().open()) {
            return built(cell);
        }
        return patch().covers(cell.position()) ? cell.withFloor(FLOOR) : cell;
    }
}
