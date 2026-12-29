package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Every random choice a generator makes, drawn from one source in order (AGENTS.md, "Randomness"), so a
 * seed makes the same level again. The draws are not logged.
 */
public final class Chance {

    private final RandomGenerator rng;

    public Chance(RandomGenerator rng) {
        this.rng = rng;
    }

    /** A value uniform in [{@code min}, {@code max}). */
    public double uniform(double min, double max) {
        return new Draws(rng).uniform(min, max).value();
    }

    /** A gaussian of {@code mean} and {@code sd}, truncated to [{@code min}, {@code max}) by rejection. */
    public double truncatedGaussian(double mean, double sd, double min, double max) {
        return new Draws(rng).truncatedGaussian(mean, sd, min, max).value();
    }

    /** One of {@code optionCount} options: a uniform draw over [0, optionCount), floored. */
    public int index(int optionCount) {
        if (optionCount < 1) {
            throw new IllegalArgumentException("nothing to choose from");
        }
        return Math.min(optionCount - 1, (int) Math.floor(uniform(0.0, optionCount)));
    }

    /** One of {@code weights.size()} options, each as likely as its weight: a categorical draw. */
    public int categorical(List<Double> weights) {
        return new Draws(rng).categorical(weights).value();
    }

    public boolean bernoulli(double probability) {
        return new Draws(rng).bernoulli(probability).value();
    }

    /**
     * A level's wall material (docs/areas.md, "Materials"): a categorical over the {@link Materials} catalogue
     * in its order by each material's {@code weight}, leaving out the materials with weight 0 (bedrock), which
     * changes neither the weights nor their order. A game's material patterns are drawn from its seed instead
     * ({@code MaterialPatterns}, libs/world-model).
     *
     * @param names those it may be; empty: any
     */
    public Material wallMaterial(List<String> names) {
        List<Material> all = Materials.standard().all().stream().filter(Material::drawable)
                .filter(material -> names.isEmpty() || names.contains(material.name())).toList();
        return all.get(categorical(all.stream().map(Material::weight).toList()));
    }

    /**
     * A fresh cell id from the same source. A level draws them after all its choices, so a seed's choices are
     * the same with or without them.
     */
    public String newCellId() {
        return ResourceKind.CELL.newId(rng);
    }
}
