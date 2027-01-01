package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.CaveGenerator;
import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Fortress;
import com.pessimisticit.scarcity.world.gen.Generator;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import java.util.Optional;

/**
 * What an area is laid out with: its {@code frame}, {@code tessellation} and {@code generator}, and what is inlaid in
 * it,
 * null with nothing.
 */
record Laying(WorldGen.Frame frame, Tessellation tessellation, Generator generator, InlaidSite site) {

    /**
     * How many times the floor of the box drawn the box of an area has whose fortress doesn't fit the one drawn: square,
     * as the fortress is about as high as wide. Its mobs, finds and scenery are still counted for the box drawn.
     */
    private static final double FORTRESS_GROWTH = 1.5;

    /**
     * How often a cave round a fortress is drawn: fewer than another, as one that fails mostly does for the fortress'
     * shape, and another ground is quicker.
     */
    private static final int FORTRESS_CAVES = 4;

    /**
     * These caves of {@code settings} with an open patch of hexagons for an altar: the outline is drawn now, then
     * the patch in it ({@link AltarSite#draw}). Empty if none fits.
     */
    Optional<Laying> withAltar(CaveGenerator.Settings settings, AltarSite.Need need, Chance chance) {
        WorldGen.Frame drawn = drawn(frame.side(), chance);
        return AltarSite.draw(drawn, need, chance).map(altar -> new Laying(drawn,
                new Tessellation.Inlaid(tessellation, new Tessellation.Hexagons(), altar.patch()),
                new CaveGenerator(settings, altar.clearing()), altar));
    }

    /**
     * These caves of {@code settings} round a fortress for a passer of {@code passer}: the cells are no smaller than its
     * doors need, the outline is drawn now, then the fortress in it ({@link Fortress#fit}). One that doesn't fit is
     * tried again in a square box of {@link #FORTRESS_GROWTH} times the floor. Empty if none fits that either.
     */
    Optional<Laying> withFortress(CaveGenerator.Settings settings, double passer, Chance chance) {
        double square = Math.sqrt(FORTRESS_GROWTH * frame.width() * frame.height());
        return fortress(settings, passer, frame.width(), frame.height(), chance)
                .or(() -> fortress(settings, passer, square, square, chance));
    }

    private Optional<Laying> fortress(CaveGenerator.Settings settings, double passer, double width, double height,
            Chance chance) {
        WorldGen.Frame box = new WorldGen.Frame(width, height, frame.side(), new Outline.Box());
        WorldGen.Frame drawn = new Laying(box, tessellation, generator, null)
                .drawn(Math.max(frame.side(), Fortress.leastSide(passer)), chance);
        List<Position> outline = drawn.outline().draw(drawn.width(), drawn.height(), chance);
        CaveGenerator.Settings few = new CaveGenerator.Settings(settings.fill(), settings.smoothing(),
                settings.minRegion(), settings.minRoomy(), FORTRESS_CAVES);
        return Fortress.fit(outline, drawn.side(), passer, chance).map(fortress -> new Laying(drawn,
                fortress.tessellation(tessellation), new CaveGenerator(few, fortress),
                new FortressSite(fortress)));
    }

    /** The frame with cells of {@code side} and its outline drawn: the box's corners when it is the whole box. */
    private WorldGen.Frame drawn(double side, Chance chance) {
        List<Position> polygon = frame.outline().draw(frame.width(), frame.height(), chance);
        List<Position> corners = polygon != null ? polygon : List.of(new Position(0.0, 0.0),
                new Position(frame.width(), 0.0), new Position(frame.width(), frame.height()),
                new Position(0.0, frame.height()));
        return new WorldGen.Frame(frame.width(), frame.height(), side,
                new Outline.Drawn(frame.outline(), corners));
    }
}
