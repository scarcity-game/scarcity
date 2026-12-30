package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Materials;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class WallMaterialTest {

    @Test
    void bedrockIsNeverDrawn() {
        SplittableRandom rng = new SplittableRandom(3);
        for (int i = 0; i < 20_000; i++) {
            assertThat(new Chance(rng).wallMaterial(List.of()).name()).isNotEqualTo(Materials.BEDROCK);
        }
    }

    @Test
    void roughRockIsTheUsualMaterialAndTimberTheOddOne() {
        SplittableRandom rng = new SplittableRandom(7);
        int rough = 0;
        int timber = 0;
        for (int i = 0; i < 2000; i++) {
            String name = new Chance(rng).wallMaterial(List.of()).name();
            rough += name.startsWith("rough-") ? 1 : 0;
            timber += List.of("oak", "pine").contains(name) ? 1 : 0;
        }
        // Weights 150 and 2 of 181.25: about 1655 and 22 in 2000.
        assertThat(rough).isBetween(1580, 1730);
        assertThat(timber).isBetween(5, 45);
    }
}
