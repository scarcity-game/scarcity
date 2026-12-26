package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Prototypes;
import java.util.List;
import org.junit.jupiter.api.Test;

class CreatureSetTest {

    @Test
    void theLargestCreatureSetsTheCellSide() {
        CreatureSet set = CreatureSet.of(List.of("goblin", "ogre", "ancient-dragon"));
        double radius = Prototypes.standard().get("ancient-dragon").radius() * (1 + 3 * Draws.VARIATION);
        assertThat(set.radius()).isEqualTo(radius);
        assertThat(set.cellSide()).isEqualTo(WorldGen.cellSize(radius)).isGreaterThan(CreatureSet.DEFAULT_CELL_SIDE);
        assertThat(CreatureSet.of(List.of("goblin", "ogre")).cellSide()).isLessThan(set.cellSide());
    }

    @Test
    void onlySmallCreaturesKeepTheDefaultCellSide() {
        assertThat(CreatureSet.of(List.of("goblin", "wild-dog")).cellSide()).isEqualTo(CreatureSet.DEFAULT_CELL_SIDE);
    }

    @Test
    void aSetNeedsACreature() {
        assertThatThrownBy(() -> CreatureSet.of(List.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
