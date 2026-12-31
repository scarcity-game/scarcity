package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import java.util.Optional;

/**
 * {@code swing-back}: after a melee blow that hurt it, the wearer's own {@code melee-attack} at the striker, if that is
 * within the {@link Reach} of its weapon, as for a {@link Strike}. No action: it takes no time.
 */
final class SwingBack implements Answer {

    static final String NAME = "swing-back";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Uses.Use use() {
        return Uses.Use.SWING_BACK;
    }

    @Override
    public Optional<EffectCall<?>> retort(Entity wearer, Entity striker, AreaView areaView,
            Effect<Damage.Params> damage) {
        if (wearer.attributes() == null || wearer.radius() == null || !new Reach(wearer, striker).inReach(areaView)) {
            return Optional.empty();
        }
        MeleeAttack blow = new MeleeAttack(damage, DiscoverSkill.INSTANCE, Noise.INSTANCE);
        return Optional.of(blow.call(new MeleeAttack.Params(wearer.id(), striker.id())));
    }
}
