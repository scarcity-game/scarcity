package com.pessimisticit.scarcity.combat;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.HERMIT;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.BoundAction;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The combat catalogue: the standard one plus docs/action-types.md's "Combat" tables, and nothing else; a throw's
 * start rules.
 */
class CombatTest {

    private static final Pattern ROW = Pattern.compile("^\\| `([a-z-]+)` \\|");
    private static final Catalogue CATALOGUE = Combat.standard();

    private static ActionSpec spec(String type, String params) {
        return new ActionSpec(type, TestArea.object(params));
    }

    private static SortedSet<String> docTable(String heading) throws IOException {
        SortedSet<String> names = new TreeSet<>();
        boolean in = false;
        for (String line : Files.readAllLines(Path.of("../../docs/action-types.md"))) {
            if (line.startsWith("#")) {
                in = line.equals("#### " + heading);
                continue;
            }
            Matcher matcher = ROW.matcher(line);
            if (in && matcher.find()) {
                names.add(matcher.group(1));
            }
        }
        return names;
    }

    @Test
    void theCombatCatalogueIsTheStandardOnePlusTheCombatTables() throws IOException {
        Catalogue standard = Catalogue.standard();
        Catalogue combat = Combat.standard();
        assertThat(docTable("Combat action types")).containsExactly(Bash.NAME, Strike.NAME, Throw.NAME);
        assertThat(docTable("Combat effect types"))
                .containsExactly(Cleave.NAME, "damage", "feel", "line-attack", MeleeAttack.NAME);

        SortedSet<String> actions = new TreeSet<>(standard.actionNames());
        actions.addAll(docTable("Combat action types"));
        SortedSet<String> effects = new TreeSet<>(standard.effectNames());
        effects.addAll(docTable("Combat effect types"));
        assertThat(combat.actionNames()).isEqualTo(actions);
        assertThat(combat.effectNames()).isEqualTo(effects);
    }

    @Test
    void theProcsAreThoseOfTheirTable() throws IOException {
        assertThat(Procs.STANDARD.names()).isEqualTo(docTable("Procs"));
    }

    @Test
    void addingTheRulesTwiceIsAnError() {
        assertThatThrownBy(() -> new Combat(Combat.standard()).withFighting()).hasMessageContaining("two types named");
    }

    private static ActionSpec throwing(String item, String target) {
        return spec("throw", "{\"item\":\"" + item + "\",\"target\":\"" + target + "\"}");
    }

    /**
     * The hermit, 3 m from the pillar, with a pebble, a longsword it can't throw, and a wall beside it if
     * {@code walled}.
     */
    private static Actor hermit(double x, boolean walled) {
        Map<String, Entity> entities = new HashMap<>(Map.of(PILLAR, TestArea.pillar().<Entity>withId(PILLAR),
                HERMIT, TestArea.hermit().<Entity>withId(HERMIT).withRadius(0.3)
                        .withPosition(new Position(x, 4.0))));
        if (walled) {
            entities.put(TestArea.WALL, TestArea.wall(6.5, 3.0, 7.0, 5.0).withId(TestArea.WALL));
        }
        FakeContext ctx = new FakeContext(TestArea.ROOM, entities, new ScriptedRandom());
        ctx.createItem(HERMIT, ItemPrototypes.standard().get("pebble"));
        ctx.createItem(HERMIT, ItemPrototypes.standard().get("longsword"));
        ctx.createItem(PILLAR, ItemPrototypes.standard().get("dagger"));
        return new Actor(HERMIT, ctx.peek(HERMIT), ctx);
    }

    @Test
    void aThrowOfWhatItCarriesSetsOffALineAttackAndTakesLessTimeWithPractice() {
        Actor self = hermit(8.0, false);
        BoundAction<?> bound = CATALOGUE.start(throwing("item:created-1", PILLAR), self);
        assertThat(bound.action()).isInstanceOf(Throw.class);
        assertThat(bound.timing()).isEqualTo(Timing.START);
        assertThat(bound.duration(self)).isEqualTo(Throw.THROW_TIME);
        Entity practised = self.entity().withSkills(Map.of("throwing", MeleeAttack.SKILL_K));
        assertThat(bound.duration(new Actor(HERMIT, practised, self.areaView())))
                .isEqualTo(Throw.THROW_TIME / (1 + Math.log(2)));
        assertThat(bound.onStart(self)).extracting(EffectCall::params)
                .isEqualTo(List.of(new LineAttack.Params(HERMIT, PILLAR, "item:created-1")));
    }

    @Test
    void aThrowNamesAThrowableItemItCarriesAndATargetInRangeWithNoWallBetween() {
        String pebble = "item:created-1";
        refused(throwing("item:created-9", PILLAR), hermit(8.0, false),
                "throw: item: " + HERMIT + " carries no item");
        refused(throwing("item:created-3", PILLAR), hermit(8.0, false),
                "throw: item: " + HERMIT + " carries no item");
        refused(throwing("item:created-2", PILLAR), hermit(8.0, false),
                "throw: item: a longsword isn't made to be thrown");
        refused(throwing(pebble, HERMIT), hermit(8.0, false), "throw: target: an entity can't throw at itself");
        refused(throwing(pebble, "entity:nobody"), hermit(8.0, false), "throw: target: no entity entity:nobody");
        refused(throwing(pebble, PILLAR), hermit(8.0, true),
                "throw: target: " + PILLAR + " is behind " + TestArea.WALL);
        // Edge to edge, 0.3 and 0.5 off the distance between centres.
        refused(throwing(pebble, PILLAR), hermit(5.0 + Throw.RANGE + 0.81, false), "beyond reach");
        assertThat(CATALOGUE.start(throwing(pebble, PILLAR), hermit(5.0 + Throw.RANGE + 0.79, false))).isNotNull();
    }

    @Test
    void theRangeGrowsWithStrengthAndDexterityAsTheWeaponSplitsThem() {
        Entity strong = TestArea.hermit().withAttributes(new Attributes(1.0, 8.0, 2.0, 1.0));
        Entity deft = TestArea.hermit().withAttributes(new Attributes(1.0, 2.0, 8.0, 1.0));
        Item dagger = ItemPrototypes.standard().get("dagger");
        Item hatchet = ItemPrototypes.standard().get("hatchet");
        assertThat(new Missile(deft, dagger).range())
                .isCloseTo(Throw.RANGE * (1 + Math.log1p(6.8 / 4.0)), within(1e-9));
        assertThat(new Missile(deft, dagger).range()).isGreaterThan(new Missile(strong, dagger).range());
        assertThat(new Missile(strong, hatchet).range()).isGreaterThan(new Missile(deft, hatchet).range());
    }

    /** The params that let a caller conjure a missile (#1547) are gone. */
    @Test
    void aThrowThatSaysWhatItsMissileIsLikeIsInvalid() {
        ActionSpec conjured = spec("throw",
                "{\"item\":\"item:created-1\",\"target\":\"" + PILLAR + "\",\"projectile\":{}}");
        assertThatThrownBy(() -> CATALOGUE.start(conjured, hermit(8.0, false))).isInstanceOf(InvalidAction.class)
                .hasMessage("throw params at 'projectile': projectile: unknown key");
    }

    private static void refused(ActionSpec actionSpec, Actor self, String message) {
        assertThatThrownBy(() -> CATALOGUE.start(actionSpec, self)).isInstanceOf(InvalidAction.class)
                .hasMessageContaining(message);
    }
}
