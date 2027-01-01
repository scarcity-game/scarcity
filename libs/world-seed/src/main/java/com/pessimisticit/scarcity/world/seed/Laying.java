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

    /** The most a fortress's cells are over the least its doors allow: bigger ones leave it too few rooms. */
    private static final double FORTRESS_SIDE = 1.05;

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
     * These caves of {@code settings} round a fortress for a passer of {@code passer}: the cells are sized for its
     * doors,
     * the outline is drawn now, then the fortress in it ({@link Fortress#fit}). Empty if none fits.
     */
    Optional<Laying> withFortress(CaveGenerator.Settings settings, double passer, Chance chance) {
        double least = Fortress.leastSide(passer);
        WorldGen.Frame box = new WorldGen.Frame(frame.width(), frame.height(), frame.side(), new Outline.Box());
        WorldGen.Frame drawn = new Laying(box, tessellation, generator, null)
                .drawn(Math.clamp(frame.side(), least, FORTRESS_SIDE * least), chance);
        List<Position> outline = drawn.outline().draw(drawn.width(), drawn.height(), chance);
        return Fortress.fit(outline, drawn.side(), passer, chance).map(fortress -> new Laying(drawn,
                fortress.tessellation(tessellation), new CaveGenerator(settings, fortress),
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
