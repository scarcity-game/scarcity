package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;

/**
 * An item that may lie on the floors of a {@link DungeonBranch} (docs/areas.md, "What lies on a floor"; #1627).
 *
 * @param prototype its item class's prototype
 * @param homeFloor the floor it is likeliest on, at least 1
 * @param most      the most of it one find is; more than 1 only for a {@code count} item, whose number is drawn
 */
public record Find(String prototype, double homeFloor, int most) {

    public Find {
        Check.of("prototype").text(prototype);
        Check.of("homeFloor").finite(homeFloor);
        if (homeFloor < 1.0 || most < 1) {
            throw new IllegalArgumentException("finds: " + prototype + "'s homeFloor and most are at least 1");
        }
    }

    /** One of {@code prototype}, likeliest on {@code homeFloor}. */
    public Find(String prototype, double homeFloor) {
        this(prototype, homeFloor, 1);
    }
}
