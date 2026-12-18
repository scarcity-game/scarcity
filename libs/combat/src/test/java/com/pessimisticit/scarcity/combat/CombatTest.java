package com.pessimisticit.scarcity.combat;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.ORBITER;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.BoundAction;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The combat catalogue: the standard one plus docs/action-types.md's "Combat" tables, and nothing else; a throw's start rules. */
class CombatTest {

    private static final Pattern ROW = Pattern.compile("^\\| `([a-z-]+)` \\|");
    private static final Catalogue CATALOGUE = Combat.standard();

    private static Actor orbiter() {
        return TestArea.actor(ORBITER, TestArea.orbiter(), Map.of(PILLAR, TestArea.pillar()));
    }

    private static ActionSpec spec(String type, String params) {
        return new ActionSpec(type, TestArea.object(params));
    }

    private static String throwAt(String at) {
        return "{\"at\":" + at + ",\"spread\":0.2,\"recovery\":2.0,\"projectile\":" + Projectiles.pebbleJson() + "}";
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
        assertThat(docTable("Combat effect types")).containsExactly("damage", "line-attack", MeleeAttack.NAME);

        SortedSet<String> actions = new TreeSet<>(standard.actionNames());
        actions.addAll(docTable("Combat action types"));
        SortedSet<String> effects = new TreeSet<>(standard.effectNames());
        effects.addAll(docTable("Combat effect types"));
        assertThat(combat.actionNames()).isEqualTo(actions);
        assertThat(combat.effectNames()).isEqualTo(effects);
    }

    @Test
    void addingTheRulesTwiceIsAnError() {
        assertThatThrownBy(() -> Combat.addTo(Combat.standard())).hasMessageContaining("two types named");
    }

    @Test
    void aStartedThrowIsBoundAndBuildsItsActionInProgress() {
        BoundAction<?> bound = CATALOGUE.start(spec("throw", throwAt("{\"x\":5.0,\"y\":4.0}")), orbiter());
        assertThat(bound.action()).isInstanceOf(Throw.class);
        ActionInProgress inProgress = bound.inProgress(orbiter().entity(), 10.0, 7L);
        assertThat(inProgress.type()).isEqualTo("throw");
        assertThat(inProgress.start()).isEqualTo(10.0);
        assertThat(inProgress.end()).isEqualTo(12.0);
        assertThat(inProgress.timing()).isEqualTo(Timing.START);
        assertThat(inProgress.seq()).isEqualTo(7L);
        assertThat(inProgress.params()).isEqualTo(TestArea.object(throwAt("{\"x\":5.0,\"y\":4.0}")));
        assertThat(bound.onStart(orbiter())).extracting(EffectCall::type).containsExactly("line-attack");
    }

    @Test
    void anUnknownParamIsInvalid() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("throw", throwAt("{\"x\":5.0,\"y\":4.0}")
                .replace("\"spread\"", "\"target\":\"" + PILLAR + "\",\"spread\"")), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("throw params at 'target': target: unknown key");
    }

    @Test
    void aBadProjectileTemplateIsInvalidBeforeTheThrowStarts() {
        String params = throwAt("{\"x\":5.0,\"y\":4.0}").replace("{\"prototype\":\"pebble\"}", "{}");
        assertThatThrownBy(() -> CATALOGUE.start(spec("throw", params), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("throw params at 'projectile.state.prototype': prototype: required");
    }

    @Test
    void aValidateFailureNamesTheActionAndTheField() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("throw", throwAt("{\"x\":8.0,\"y\":4.0}")), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessageStartingWith("throw: at: must differ from the entity's position");
    }
}
