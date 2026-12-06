package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import java.util.List;

/**
 * The material choice of level generation (docs/resources.md, "Materials"): what a level's walls
 * are made of, a categorical draw over the {@link Materials} catalogue in its order, leaving out the
 * materials with weight 0 (bedrock), which changes neither the weights nor their order. A game's material
 * patterns are drawn from its seed instead ({@code MaterialPatterns}, libs/world-model).
 */
public final class MaterialDraws {

    private MaterialDraws() {
    }

    /** A level's wall material: a categorical over the catalogue by each material's {@code weight}. */
    public static Material wall(Chance chance) {
        List<Material> all = Materials.all().stream().filter(Material::drawable).toList();
        return all.get(chance.categorical(all.stream().map(Material::weight).toList()));
    }
}
