package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Prototypes;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The creature set of an area definition (#1519): the prototypes that may appear in it, its dens' spawn
 * choices and any mob seeded directly. An area builder takes it first, then sizes the cells for it: this is
 * the one place that does.
 *
 * <p>A creature made from a prototype has its radius varied about the prototype's ({@link Draws#vary}, unlogged,
 * sd {@link Draws#VARIATION} of the radius), so the set plans for {@link #RADIUS_SPREADS} standard deviations
 * above the largest prototype radius: {@link #radius()}, mean times
 * {@code 1 + RADIUS_SPREADS * VARIATION} (the draw is truncated at twice the mean, which is farther, and a
 * draw above this bound has probability 0.13%). {@link #cellSide()} is the least cell side a creature of that
 * radius passes through a one-cell opening with clearance ({@link WorldGen#cellSize}: its diameter fills at
 * most {@link WorldGen#FILL} of the opening), never below {@link #DEFAULT_CELL_SIDE}, the side of an area of
 * small creatures ({@link WorldGen#MIN_CELL}).
 */
public record CreatureSet(Set<String> prototypes) {

    /** How many standard deviations of the radius variation above the mean the set allows for. */
    public static final double RADIUS_SPREADS = 3.0;

    /** The factor on a prototype's radius the set allows for: the mean plus {@link #RADIUS_SPREADS} sd. */
    public static final double RADIUS_BOUND = 1.0 + RADIUS_SPREADS * Draws.VARIATION;

    /** The cell side of an area whose creatures are all small, and the least of any. */
    public static final double DEFAULT_CELL_SIDE = WorldGen.MIN_CELL;

    public CreatureSet {
        Check.of("prototypes").required(prototypes);
        if (prototypes.isEmpty()) {
            throw new IllegalArgumentException("prototypes: at least one is needed");
        }
        prototypes = Set.copyOf(prototypes);
    }

    /** The set of {@code prototypes}, each a prototype's name (repeats count once). */
    public static CreatureSet of(Collection<String> prototypes) {
        return new CreatureSet(new LinkedHashSet<>(prototypes));
    }

    /**
     * The radius the biggest creature of the set may have: the largest prototype radius times {@link #RADIUS_BOUND}.
     */
    public double radius() {
        return RADIUS_BOUND * prototypes.stream().mapToDouble(prototype -> Prototypes.standard().get(prototype)
                .radius()).max()
                .orElseThrow();
    }

    /**
     * The cell side of an area of this set: the least {@link WorldGen#cellSize} of {@link #radius()}, and at least
     * {@link #DEFAULT_CELL_SIDE}.
     */
    public double cellSide() {
        return Math.max(DEFAULT_CELL_SIDE, WorldGen.cellSize(radius()));
    }
}
