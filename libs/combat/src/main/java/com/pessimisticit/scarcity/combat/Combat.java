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
public record Combat(Catalogue catalogue) {

    /**
     * The catalogue with {@code strike}, {@code bash}, {@code throw}, {@code melee-attack}, {@code cleave},
     * {@code line-attack}, {@code damage} and {@code feel}; a hit's damage kills at 0 hp (#450). The catalogue has no
     * {@code damage} of its own.
     */
    public Catalogue withFighting() {
        Damage damage = Damage.INSTANCE;
        DiscoverSkill discoverSkill = DiscoverSkill.INSTANCE;
        MeleeAttack meleeAttack = new MeleeAttack(damage, discoverSkill, Noise.INSTANCE);
        Cleave cleave = new Cleave(damage, discoverSkill, Noise.INSTANCE);
        Settle settle = new Settle(CreateItem.INSTANCE, Stack.INSTANCE);
        LineAttack lineAttack = new LineAttack(damage, discoverSkill, settle, new Break(settle), Noise.INSTANCE);
        return catalogue.with(
                List.of(new Strike(meleeAttack, cleave), new Bash(meleeAttack), new Throw(lineAttack)),
                List.of(meleeAttack, cleave, lineAttack, damage, Feel.INSTANCE));
    }

    /** {@link Catalogue#standard()} with the fighting rules: what services/world runs. */
    public static Catalogue standard() {
        return new Combat(Catalogue.standard()).withFighting();
    }
}
