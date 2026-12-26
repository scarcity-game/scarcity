package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Draws;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** A drawn cell side (#395) and the truncated gaussian it is drawn with. */
class WorldGenSideTest {

    private static final double PASSER = 0.3;

    private static final WorldGen WORLD_GEN = new WorldGen(new Tessellation.Squares(),
            new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT));

    private static Layout make(double side) {
        return WORLD_GEN.make(new WorldGen.Frame(24.0, 18.0, side, new Outline.Box()), PASSER, new SplittableRandom(3));
    }

    @Test
    void aSideAtOrAboveTheLeastIsUsedAndOneBelowIsRefused() {
        double least = WorldGen.cellSize(PASSER);
        Layout plain = WORLD_GEN.make(Frames.box(24.0, 18.0, PASSER), PASSER, new SplittableRandom(3));

        assertThat(make(1.5 * least).cells().size()).isLessThan(plain.cells().size());
        assertThat(make(least).cells()).isEqualTo(plain.cells());
        assertThatThrownBy(() -> make(least - 0.01)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cell side");
    }

    @Test
    void aTruncatedGaussianIsTheModelsDrawWithinItsBounds() {
        double value = new Chance(new SplittableRandom(1)).truncatedGaussian(1.0, 0.5, 0.5, 2.0);

        assertThat(value).isBetween(0.5, 2.0)
                .isEqualTo(new Draws(new SplittableRandom(1)).truncatedGaussian(1.0, 0.5, 0.5, 2.0).value());
    }
}
