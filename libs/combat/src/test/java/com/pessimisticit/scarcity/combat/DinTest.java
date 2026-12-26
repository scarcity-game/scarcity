package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** How loud blows are (docs/actions.md, "Hearing"). */
class DinTest {

    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000020";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000021";

    /** The noise of a goblin's bare blow, whose hit draw comes out {@code sds} from its mean. */
    private static Noise.Params blow(double sds) {
        Entity goblin = Prototypes.standard().get("goblin");
        FakeContext ctx = new FakeContext(TestArea.ROOM, Map.of(STRIKER, goblin.withPosition(new Position(4.0, 4.0)),
                TARGET, goblin.withPosition(new Position(5.0, 4.0))), new ScriptedRandom().normal(sds));
        new MeleeAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, Noise.INSTANCE)
                .run(new MeleeAttack.Params(STRIKER, TARGET), ctx);
        return (Noise.Params) ctx.triggered.getLast().params();
    }

    @Test
    void bludgeoningIsLouderThanSlashingAndSlashingThanPiercing() {
        double slashing = new Din(DamageTypes.SLASHING).hit();
        assertThat(new Din(DamageTypes.BLUDGEONING).hit()).isGreaterThan(slashing);
        assertThat(slashing).isGreaterThan(new Din(DamageTypes.PIERCING).hit());
    }

    @Test
    void aBlowOfMixedTypesIsAsLoudAsItsLoudest() {
        assertThat(new Din(new DamageTypes(0.1, 0.9, 0.0)).hit()).isEqualTo(new Din(DamageTypes.SLASHING).hit());
    }

    @Test
    void aBlowSoundsWhereTheStrikerStandsAndAMissIsQuieter() {
        Noise.Params hit = blow(5.0);
        assertThat(hit.kind()).isEqualTo(Noise.Kind.FIGHT);
        assertThat(hit.by()).isEqualTo(STRIKER);
        assertThat(hit.from()).isEqualTo(new Position(4.0, 4.0));
        assertThat(blow(-5.0).loudness()).isEqualTo(hit.loudness() * Din.MISS);
    }
}
