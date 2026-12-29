package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class WallMaterialTest {

    @Test
    void aLevelsMaterialIsOneCategoricalDrawByWeight() {
        Material material = new Chance(new SplittableRandom(1)).wallMaterial(List.of());

        int index = new Draws(new SplittableRandom(1)).categorical(LEGACY_WEIGHTS).value();
        assertThat(Materials.standard().get(LEGACY_NAMES.get(index))).isEqualTo(material);
    }

    /** The catalogue's weights as they were before bedrock: the draw's params must stay these. */
    private static final List<Double> LEGACY_WEIGHTS =
            List.of(6.0, 5.0, 4.0, 3.0, 3.0, 2.0, 1.0, 3.0, 1.0, 1.0, 1.0, 0.5, 0.25, 0.5);
    private static final List<String> LEGACY_NAMES = List.of("granite", "limestone", "sandstone", "basalt", "slate",
            "marble", "obsidian", "brick", "concrete", "oak", "pine", "iron", "steel", "ice");

    @Test
    void theLevelMaterialDrawIsAsItWasBeforeBedrock() {
        for (long seed = 0; seed < 5000; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            Material material = new Chance(rng).wallMaterial(List.of());

            SplittableRandom expected = new SplittableRandom(seed);
            int index = new Draws(expected).categorical(LEGACY_WEIGHTS).value();
            assertThat(material.name()).isEqualTo(LEGACY_NAMES.get(index));
            assertThat(rng.nextLong()).as("one draw, as before").isEqualTo(expected.nextLong());
        }
    }

    @Test
    void bedrockIsNeverDrawn() {
        SplittableRandom rng = new SplittableRandom(3);
        for (int i = 0; i < 20_000; i++) {
            assertThat(new Chance(rng).wallMaterial(List.of()).name()).isNotEqualTo(Materials.BEDROCK);
        }
    }

    @Test
    void stoneIsTheUsualMaterial() {
        SplittableRandom rng = new SplittableRandom(7);
        int granite = 0;
        int oak = 0;
        for (int i = 0; i < 2000; i++) {
            String name = new Chance(rng).wallMaterial(List.of()).name();
            granite += name.equals("granite") ? 1 : 0;
            oak += name.equals("oak") ? 1 : 0;
        }
        // Weights 6 and 1 of 31.25: about 384 and 64 in 2000.
        assertThat(granite).isBetween(300, 470);
        assertThat(oak).isBetween(30, 110);
    }
}
