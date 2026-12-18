package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Slot;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A piece worn to protect (docs/resources.md, "Armour"): its {@code armour}, from its class with the protection
 * varied when it is made ({@link #varied}). A category by where it is worn ({@link Headgear}, {@link BodyArmour},
 * {@link Handwear}, {@link Legwear}, {@link Footwear}) gives its slot; a piece of a slot with one kind of piece
 * ({@link Cloak}, {@link HideBarding}) names its own. The item class holds the numbers.
 */
public abstract class Armour extends Equippable {

    private ArmourStats armour;

    protected Armour(String prototype, String name, double grams, Slot slot, ArmourStats armour) {
        super(prototype, name, grams, List.of(slot));
        this.armour = armour;
    }

    /** What it protects with. */
    public final ArmourStats armour() {
        return armour;
    }

    /** {@code protection × coverage}. */
    @Override
    public final Protection protection() {
        return armour.worn();
    }

    /** The same piece with its protection varied ({@link ArmourStats#vary}). */
    @Override
    public final Item varied(RandomGenerator rng) {
        Armour copy = copy();
        copy.armour = armour.vary(rng);
        copy.validate();
        return copy;
    }

    /** Its protection times the quality's. */
    @Override
    protected final void scale(Quality factors) {
        armour = armour.scaled(factors.protection());
    }

    @Override
    protected void validate() {
        super.validate();
        Check.required(armour, "armour");
    }
}
