package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.rules.Break;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.CreateItem;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Settle;
import com.pessimisticit.scarcity.world.model.rules.Stack;
import java.util.List;

/**
 * The fighting rules (docs/action-types.md, "Combat"), wired to each other and added to a catalogue: every rule
 * that decides whether something is hit and how much it is hurt ({@code strike}, {@code bash}, {@code throw}, their
 * attacks and {@code damage}). The world model holds the state they change; the math lives here.
 */
public final class Combat {

    private Combat() {
    }

    /**
     * {@code base} with {@code strike}, {@code bash}, {@code throw}, {@code melee-attack}, {@code line-attack} and
     * {@code damage}; a hit's damage kills at 0 hp (#450). {@code base} has no {@code damage} of its own.
     */
    public static Catalogue addTo(Catalogue base) {
        Damage damage = Damage.INSTANCE;
        DiscoverSkill discoverSkill = DiscoverSkill.INSTANCE;
        MeleeAttack meleeAttack = new MeleeAttack(damage, discoverSkill, Noise.INSTANCE);
        Settle settle = new Settle(CreateItem.INSTANCE, Stack.INSTANCE);
        LineAttack lineAttack = new LineAttack(damage, discoverSkill, settle, new Break(settle), Noise.INSTANCE);
        return base.with(
                List.of(new Strike(meleeAttack), new Bash(meleeAttack), new Throw(lineAttack)),
                List.of(meleeAttack, lineAttack, damage));
    }

    /** {@link Catalogue#standard()} with the fighting rules: what services/world runs. */
    public static Catalogue standard() {
        return addTo(Catalogue.standard());
    }
}
