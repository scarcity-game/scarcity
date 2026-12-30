package com.pessimisticit.scarcity.world.model.rules;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.HERMIT;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Timing;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The standard catalogue against docs/action-types.md, and the start rules. */
class CatalogueTest {

    private static final Catalogue CATALOGUE = Catalogue.standard();
    private static final Pattern ROW = Pattern.compile("^\\| `([a-z-]+)` \\|");

    /** The first-column names of the table under {@code ### <heading>} in docs/action-types.md. */
    private static SortedSet<String> docTable(String heading) throws IOException {
        List<String> lines = Files.readAllLines(Path.of("../../docs/action-types.md"));
        SortedSet<String> names = new TreeSet<>();
        boolean in = false;
        for (String line : lines) {
            if (line.startsWith("#")) {
                in = line.equals("### " + heading);
                continue;
            }
            Matcher matcher = ROW.matcher(line);
            if (in && matcher.find()) {
                names.add(matcher.group(1));
            }
        }
        return names;
    }

    private static Actor hermit() {
        return TestArea.actor(HERMIT, TestArea.hermit(), Map.of(PILLAR, TestArea.pillar()));
    }

    private static ActionSpec spec(String type, String params) {
        return new ActionSpec(type, TestArea.object(params));
    }

    /** An effect of {@code name} that does nothing, as a rules lib would add. */
    private static Effect<Destroy.Params> named(String name) {
        return new Effect<>() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Class<Destroy.Params> params() {
                return Destroy.Params.class;
            }

            @Override
            public void run(Destroy.Params params, EffectContext ctx) {
            }
        };
    }

    @Test
    void withAddsALibsTypesAndRefusesANameAlreadyThere() {
        Catalogue standard = Catalogue.standard();
        Catalogue more = standard.with(List.of(), List.of(named("echo")));
        assertThat(more.effectNames()).contains("echo").containsAll(standard.effectNames());
        assertThat(more.actionNames()).isEqualTo(standard.actionNames());
        assertThatThrownBy(() -> standard.with(List.of(), List.of(named("destroy"))))
                .hasMessageContaining("two types named 'destroy'");
    }

    @Test
    void theStandardCatalogueIsTheDocTables() throws IOException {
        assertThat(docTable("Action types")).containsExactly("age", "arrive", "decay", "dig", "drink", "drop", "equip",
                "fill", "pick-up", "rest", "sleep", "step", "train", "traverse", "unequip", "wait", "yell");
        assertThat(CATALOGUE.actionNames()).isEqualTo(docTable("Action types"));
        assertThat(CATALOGUE.effectNames()).isEqualTo(docTable("Effect types"));
    }

    @Test
    void everyTypeIsFoundByItsOwnName() {
        CATALOGUE.actionNames().forEach(actionName ->
                assertThat(CATALOGUE.action(actionName).orElseThrow().name()).isEqualTo(actionName));
        CATALOGUE.effectNames().forEach(effectName ->
                assertThat(CATALOGUE.effect(effectName).orElseThrow().name()).isEqualTo(effectName));
        assertThat(CATALOGUE.action("circle-step")).isEmpty();
    }

    @Test
    void twoTypesWithOneNameAreAnError() {
        assertThatThrownBy(() -> Catalogue.of(List.of(Wait.INSTANCE, Wait.INSTANCE), List.of()))
                .hasMessage("two types named 'wait'");
    }

    @Test
    void anUnknownTypeIsInvalid() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("circle-step", "{}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("type: unknown action 'circle-step'");
    }

    @Test
    void aTypeNotInTheEntitysActionsIsInvalid() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("decay", "{\"duration\":1.0}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("decay: not in the entity's actions [step, wait, throw]");
        assertThatThrownBy(() -> CATALOGUE.listed(spec("decay", "{}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("decay: not in the entity's actions [step, wait, throw]");
    }

    @Test
    void listedChecksOnlyTheTypeNotTheParams() {
        assertThat(CATALOGUE.listed(spec("wait", "{}"), hermit())).isSameAs(Wait.INSTANCE);
        assertThatThrownBy(() -> CATALOGUE.listed(spec("circle-step", "{}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("type: unknown action 'circle-step'");
    }

    @Test
    void paramsThatDoNotDecodeNameTheField() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("step", "{}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("step params at 'to': to: required");
        assertThatThrownBy(() -> CATALOGUE.start(spec("step", "{\"to\":{\"x\":1.0}}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("step params at 'to.y': y: required");
        assertThatThrownBy(() -> CATALOGUE.start(spec("wait", "{\"duration\":0.0}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("wait params: duration: must be > 0, got 0.0");
        assertThatThrownBy(() -> CATALOGUE.start(spec("wait", "{\"duration\":\"1.0\"}"), hermit()))
                .isInstanceOf(InvalidAction.class)
                .hasMessageStartingWith("wait params at 'duration': ");
    }

    @Test
    void aDurationThatIsNotPositiveAndFiniteIsInvalid() {
        Catalogue cat = Catalogue.of(List.of(new Instant()), List.of());
        Entity self = TestArea.hermit();
        Actor actor = TestArea.actor(HERMIT, self.withActions(List.of("instant")), Map.of());
        assertThatThrownBy(() -> cat.start(spec("instant", "{}"), actor))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("instant: duration: must be positive and finite, got 0.0");
    }

    @Test
    void resumeDecodesWithoutTheStartRules() {
        ActionInProgress decaying = new ActionInProgress("decay", TestArea.object("{\"duration\":20.0}"),
                10.0, 30.0, Timing.END, null);
        BoundAction<?> bound = CATALOGUE.resume(decaying);
        assertThat(bound.params()).isEqualTo(new Decay.Params(20.0));
        assertThat(bound.onEnd(hermit())).containsExactly(Destroy.INSTANCE.call(new Destroy.Params(HERMIT)));
        ActionInProgress broken = new ActionInProgress("decay", TestArea.object("{}"), 10.0, 30.0, Timing.END, null);
        assertThatThrownBy(() -> CATALOGUE.resume(broken)).isInstanceOf(InvalidAction.class)
                .hasMessage("decay params at 'duration': duration: required");
    }

    /** An action that takes no time, which no start may have. */
    private static final class Instant implements Action<Instant.Params> {
        record Params() {
        }

        @Override
        public String name() {
            return "instant";
        }

        @Override
        public Class<Params> params() {
            return Params.class;
        }

        @Override
        public Timing timing() {
            return Timing.NONE;
        }

        @Override
        public double duration(Params params, Actor self) {
            return 0.0;
        }
    }
}
