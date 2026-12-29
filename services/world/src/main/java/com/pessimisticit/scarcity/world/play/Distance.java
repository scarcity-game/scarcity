package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Missile;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.InvalidAction;

/** How near a creature a walk up to it ends, edge to edge. */
sealed interface Distance {

    /**
     * What it is in metres for {@code walker}.
     *
     * @throws InvalidAction if it can't be worked out: it carries no such thing to throw
     */
    Keep of(Walker walker);

    /**
     * The distance {@code words} name, or say in metres.
     *
     * @param item what is to be thrown, only with {@code throw}; else null
     * @throws IllegalArgumentException if they do neither
     */
    static Distance named(String words, String item) {
        if ("throw".equals(words)) {
            return new Throw(item);
        }
        if (item != null) {
            throw new IllegalArgumentException("item: only with the distance \"throw\"");
        }
        return "strike".equals(words) ? new Strike() : metres(words);
    }

    private static Distance metres(String words) {
        try {
            return new Metres(Double.parseDouble(words));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("distance: must be metres, \"strike\" or \"throw\", got " + words, e);
        }
    }

    /**
     * Where a walk ends, in metres.
     *
     * @param gap where the walker stops
     * @param enough no walk is needed from this near
     */
    record Keep(double gap, double enough) {

        /** The gap left, as a share of a reach: inside it, or the creature is out of it again at its next move. */
        private static final double SHARE = 0.9;

        private static Keep within(double reach) {
            return new Keep(SHARE * reach, reach);
        }
    }

    /** That many metres. */
    record Metres(double metres) implements Distance {

        public Metres {
            Check.of("distance").nonNegative(metres);
        }

        @Override
        public Keep of(Walker walker) {
            return new Keep(metres, metres + Walker.ROUNDING);
        }
    }

    /** Within reach of what the walker strikes with. */
    record Strike() implements Distance {

        @Override
        public Keep of(Walker walker) {
            return Keep.within(new Arms(walker.entity()).reach());
        }
    }

    /** As far as the walker throws {@code item}, which it carries. */
    record Throw(String item) implements Distance {

        public Throw {
            Check.of("item").text(item);
        }

        @Override
        public Keep of(Walker walker) {
            return Keep.within(Missile.of(walker.shown(), walker.id(), item).range());
        }
    }
}
