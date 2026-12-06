package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Draws;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** A drawn cell side (#395) and the truncated gaussian it is drawn with. */
class WorldGenSideTest {

    private static final double PASSER = 0.3;

    private static Layout make(double side) {
        return WorldGen.make(24.0, 18.0, PASSER, side, new Tessellation.Squares(),
                new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT), new SplittableRandom(3));
    }

    @Test
    void aSideAtOrAboveTheLeastIsUsedAndOneBelowIsRefused() {
        double least = WorldGen.cellSize(PASSER);
        Layout plain = WorldGen.make(24.0, 18.0, PASSER, new Tessellation.Squares(),
                new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT), new SplittableRandom(3));

        assertThat(make(1.5 * least).cells().size()).isLessThan(plain.cells().size());
        assertThat(make(least).cells()).isEqualTo(plain.cells());
        assertThatThrownBy(() -> make(least - 0.01)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cell side");
    }

    @Test
    void aTruncatedGaussianIsTheModelsDrawWithinItsBounds() {
        double value = new Chance(new SplittableRandom(1)).truncatedGaussian(1.0, 0.5, 0.5, 2.0);

        assertThat(value).isBetween(0.5, 2.0)
                .isEqualTo(Draws.truncatedGaussian(new SplittableRandom(1), 1.0, 0.5, 0.5, 2.0).value());
    }
}
