package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import java.util.List;
import java.util.stream.DoubleStream;

/** An area laid out, with nothing on it yet: its {@code layout}, what made it, and who will live there. */
record Ground(AreaShape.Box box, Population population, double passerRadius, AreaShape shape,
        AltarSite.Laying laying, Layout layout) {

    /** Where its altar is; null without one. */
    AltarSite altarSite() {
        return laying.altarSite();
    }

    /** Its layout with an altar's patch floored. */
    Layout paved() {
        return altarSite() == null ? layout : altarSite().paved(layout);
    }

    /** Whether no stairs up is within {@link Population#ARRIVAL_CLEAR} of an altar's guards. */
    boolean clearOfGuards() {
        return altarSite() == null || altarSite().apart(layout.ups(), Population.ARRIVAL_CLEAR);
    }

    /**
     * Whether its altar shuts no way and leaves every stairs in reach, for a person and the widest creature the area
     * is made for: the cells may be too big for the room the patch has.
     */
    boolean clearOfAltar() {
        if (altarSite() == null) {
            return true;
        }
        Reach reach = new Reach(layout);
        return DoubleStream.of(GeneratedAreas.PASSER_RADIUS, passerRadius).allMatch(radius -> reach.passes(
                altarSite().middle(), AltarSite.altarRadius(), radius, layout.stairs()));
    }

    /** Whether it has {@code ups} stairs up and at least {@code leastDowns} down. */
    boolean holds(int ups, int leastDowns) {
        return layout.ups().size() == ups && layout.downs().size() >= leastDowns;
    }

    /** Its open floor, in square metres. */
    double floorArea() {
        return floorArea(layout.cells());
    }

    /** The area of the floor among {@code cells}, in square metres. */
    static double floorArea(List<Cell> cells) {
        return cells.stream().filter(cell -> cell.kind() == Cell.Kind.FLOOR).mapToDouble(Cell::area).sum();
    }
}
