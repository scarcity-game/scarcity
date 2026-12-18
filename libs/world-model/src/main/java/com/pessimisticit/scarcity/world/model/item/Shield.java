package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.ShieldStats;
import com.pessimisticit.scarcity.world.model.Slot;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A shield, held in the off hand (docs/resources.md, "Armour"): its {@code armour} protects as a piece's does, its
 * {@code shield} adds to its holder's evasion, and it lets its holder {@code bash} (libs/combat). A special shield
 * overrides {@link #actions} to offer more. The item class holds the numbers.
 */
public abstract class Shield extends Equippable {

    /** The action every shield offers: a blow with it (libs/combat's {@code Bash}). */
    public static final String BASH = "bash";

    private ArmourStats armour;
    private ShieldStats shield;

    protected Shield(String prototype, String name, double grams, ArmourStats armour, ShieldStats shield) {
        super(prototype, name, grams, List.of(Slot.HAND_OFF));
        this.armour = armour;
        this.shield = shield;
    }

    /** What it protects with. */
    public final ArmourStats armour() {
        return armour;
    }

    /** What it adds to its holder's evasion. */
    public final ShieldStats shield() {
        return shield;
    }

    @Override
    public List<String> actions() {
        return List.of(BASH);
    }

    /** {@code protection × coverage}. */
    @Override
    public final Protection protection() {
        return armour.worn();
    }

    @Override
    public final double evasion() {
        return shield.evasion();
    }

    /** The same shield with its protection varied ({@link ArmourStats#vary}); its evasion is a design value. */
    @Override
    public final Item varied(RandomGenerator rng) {
        Shield copy = copy();
        copy.armour = armour.vary(rng);
        copy.validate();
        return copy;
    }

    /** Its protection, and its evasion by the accuracy factor (how well it handles), times the quality's. */
    @Override
    protected final void scale(Quality factors) {
        armour = armour.scaled(factors.protection());
        shield = shield.scaled(factors.accuracy());
    }

    @Override
    protected void validate() {
        super.validate();
        Check.required(armour, "armour");
        Check.required(shield, "shield");
    }
}
