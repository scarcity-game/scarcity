package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The odds of a strike are those of the draws the strike makes. */
class StrikeOddsTest {

    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000020";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000021";

    /** A goblin of the reference size, dexterity 5, no skills, with a weapon of {@code accuracy}. */
    private static Entity goblin(double accuracy) {
        return ((Creature) Prototypes.standard().get("goblin").withPosition(new Position(5.0, 4.0))
                .withRadius(MeleeAttack.REFERENCE_RADIUS).withAttributes(new Attributes(1.0, 4.0, 5.0, 1.0))
                .withSkills(Map.of()))
                .withNaturalWeapon(
                        new WeaponStats("unarmed", 2.0, new DamageTypes(0.5, 0.0, 0.5), accuracy, 0.3, 1.5, 0.0, null));
    }

    private static FakeContext fight(Entity striker, Entity target, ScriptedRandom rng) {
        return new FakeContext(TestArea.ROOM, Map.of(STRIKER, striker, TARGET, target), rng);
    }

    private static StrikeOdds odds(Entity striker, Entity target) {
        return StrikeOdds.of(fight(striker, target, new ScriptedRandom()), STRIKER, TARGET);
    }

    @Test
    void evenAccuracyAndEvasionHitHalfTheTimeAndTwiceItEightyFourPercent() {
        assertThat(odds(goblin(1.0), goblin(1.0)).hit().chance()).isCloseTo(0.5, within(1e-6));
        assertThat(odds(goblin(2.0), goblin(1.0)).hit().chance()).isCloseTo(0.8390, within(1e-4));
        assertThat(odds(goblin(0.5), goblin(1.0)).hit().chance()).isCloseTo(0.1610, within(1e-4));
    }

    @Test
    void theyAreTheDrawsTheStrikeMakesAndTheHpItTakes() {
        Entity striker = goblin(1.3).withSkills(Map.of("unarmed", 4.0));
        Entity target = goblin(1.0).withSkills(Map.of("dodging", 2.0));
        StrikeOdds odds = odds(striker, target);

        // Both draws come out at their means: a hit, not a crushing one.
        FakeContext ctx = fight(striker, target, new ScriptedRandom().uniform(0.9).normal(0.0, 0.0));
        MeleeAttack attack = new MeleeAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, Noise.INSTANCE);
        attack.run(new MeleeAttack.Params(STRIKER, TARGET), ctx);
        Draw.Gaussian hit = (Draw.Gaussian) ctx.draws.get(0).draw();
        assertThat(odds.hit().mean()).isEqualTo(hit.mean());
        assertThat(odds.hit().sd()).isEqualTo(hit.sd());
        MeleeAttack.Result struck = (MeleeAttack.Result) ctx.result;
        assertThat(odds.hit().accuracy()).isEqualTo(struck.accuracy().value());
        assertThat(odds.hit().evasion()).isEqualTo(struck.evasion().value());

        Damage.Params blow = ctx.triggered.stream().map(call -> call.params())
                .filter(Damage.Params.class::isInstance).map(Damage.Params.class::cast).findFirst().orElseThrow();
        Damage.INSTANCE.run(blow, ctx);
        Damage.Result result = (Damage.Result) ctx.result;
        StrikeOdds.Wound.Drawn plain = odds.damage().plain();
        assertThat(plain.mode()).isCloseTo(result.taken(), within(1e-9));
        assertThat(plain.left() / plain.mode()).isCloseTo(struck.force().left(), within(1e-9));
        assertThat(plain.right() / plain.mode()).isCloseTo(struck.force().right(), within(1e-9));
        assertThat(odds.duration()).isEqualTo(new Strike(attack, null)
                .duration(new Strike.Params(TARGET), new Actor(STRIKER, striker, ctx)));
    }

    @Test
    void armourLessensTheDamage() {
        assertThat(odds(goblin(1.0), goblin(1.0)).damage().mean())
                .isGreaterThan(odds(goblin(1.0), Prototypes.standard().get("hill-giant")
                .withPosition(new Position(5.0, 4.0)))
                        .damage().mean());
    }

    @Test
    void thereAreNoneWithoutAttributesOrHp() {
        assertThatThrownBy(() -> odds(TestArea.hermit(), goblin(1.0))).isInstanceOf(InvalidAction.class)
                .hasMessageContaining("no attributes");
        assertThatThrownBy(() -> odds(goblin(1.0), TestArea.hermit())).isInstanceOf(InvalidAction.class)
                .hasMessageContaining("no hp");
    }
}
