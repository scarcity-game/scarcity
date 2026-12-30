package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.combat.Threats.Grade;
import com.pessimisticit.scarcity.combat.Threats.Threat;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Span;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import com.pessimisticit.scarcity.world.model.Wielding;
import com.pessimisticit.scarcity.world.model.WornEnchantment;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** How dangerous each creature in sight is to a character of one's level. */
class ThreatsTest {

    private static final String SELF = "entity:00000000-0000-4000-8000-000000000020";
    private static final String FOE = "entity:00000000-0000-4000-8000-000000000021";

    private static Creature mob(String species, String id, double x) {
        return (Creature) Prototypes.standard().get(species).withPosition(new Position(x, 4.0)).withId(id);
    }

    private static Entity self(double level) {
        Creature goblin = mob("goblin", SELF, 2.0);
        return goblin.withAttributes(goblin.attributes().withLevel(level));
    }

    private static Creature foe(String species) {
        return mob(species, FOE, 9.0);
    }

    private static List<Threat> threats(Entity self, Entity foe) {
        FakeContext view = new FakeContext(TestArea.ROOM, Map.of(SELF, self, FOE, foe), new ScriptedRandom());
        return new Threats(new Actor(SELF, self, view)).all();
    }

    private static Grade grade(Entity self, Entity foe) {
        List<Threat> all = threats(self, foe);
        assertThat(all).extracting(Threat::entity).containsExactly(FOE);
        return all.getFirst().threat();
    }

    private static Creature hastened(Entity creature) {
        Map<Capacity, Double> changes = Map.of(Capacity.SPEED, 2.0, Capacity.STRENGTH, 5.0);
        return ((Creature) creature).withEffect(new TimedEffect("haste", null, changes, null, Span.of(1000.0)), 0.0);
    }

    private static Creature armed(Entity creature) {
        Item sword = ItemPrototypes.standard().get("longsword");
        return ((Creature) creature).withWielding(new Wielding(((Weapon) sword).weapon(), sword.mass()));
    }

    @Test
    void itFallsAsOnesLevelPassesEachBound() {
        Entity ogre = foe("ogre");
        assertThat(grade(self(2.0), ogre)).isEqualTo(Grade.DEADLY);
        assertThat(grade(self(5.0), ogre)).isEqualTo(Grade.HARD);
        assertThat(grade(self(5.99), ogre)).as("the same level still").isEqualTo(Grade.HARD);
        assertThat(grade(self(6.0), ogre)).isEqualTo(Grade.FAIR);
        assertThat(grade(self(12.0), ogre)).isEqualTo(Grade.EASY);
    }

    @Test
    void itIsTheSameHoweverEitherIsNow() {
        Entity self = self(5.0);
        Creature ogre = foe("ogre");
        for (Entity mine : List.of(self, self.withHp(1.0), hastened(self), armed(self))) {
            for (Entity its : List.of(ogre, ogre.withHp(1.0), hastened(ogre), armed(ogre),
                    ogre.withPosition(new Position(2.5, 4.0)))) {
                assertThat(grade(mine, its)).isEqualTo(Grade.HARD);
            }
        }
    }

    @Test
    void whatItWasMadeAsCounts() {
        Creature ogre = foe("ogre");
        assertThat(grade(self(5.0), ogre.withAttributes(ogre.attributes().withLevel(11.0)))).isEqualTo(Grade.DEADLY);
        MobEnchantment shelled = Content.get().mobEnchantments().stream()
                .filter(kind -> kind.word().equals("stone-shelled")).findFirst().orElseThrow();
        assertThat(grade(self(5.0), ogre.withEnchantments(
                List.of(WornEnchantment.own(shelled.enchantment(), shelled.worth()))))).isEqualTo(Grade.DEADLY);
    }

    @Test
    void oneThatCannotStrikeIsEasy() {
        assertThat(grade(self(1.0), foe("troll").withAttributes(null))).isEqualTo(Grade.EASY);
    }

    @Test
    void oneWithNoLevelIsRefused() {
        Entity none = self(1.0).withAttributes(null);
        assertThatThrownBy(() -> threats(none, foe("goblin"))).isInstanceOf(InvalidAction.class)
                .hasMessageContaining("has no attributes");
    }
}
