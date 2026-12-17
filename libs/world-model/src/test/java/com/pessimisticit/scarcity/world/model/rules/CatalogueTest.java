package com.pessimisticit.scarcity.world.model.rules;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.ORBITER;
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

    private static Actor orbiter() {
        return TestArea.actor(ORBITER, TestArea.orbiter(), Map.of(PILLAR, TestArea.pillar()));
    }

    private static ActionSpec spec(String type, String params) {
        return new ActionSpec(type, TestArea.object(params));
    }

    private static String throwAt(String at) {
        return "{\"at\":" + at + ",\"spread\":0.2,\"recovery\":2.0,\"projectile\":" + TestArea.projectileJson() + "}";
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
        assertThat(docTable("Action types")).containsExactly("age", "arrive", "decay", "dig", "drop", "equip", "fill",
                "pick-up", "spawn", "step", "throw", "traverse", "unequip", "wait");
        assertThat(CATALOGUE.actionNames()).isEqualTo(docTable("Action types"));
        assertThat(CATALOGUE.effectNames()).isEqualTo(docTable("Effect types"));
    }

    @Test
    void everyTypeIsFoundByItsOwnName() {
        CATALOGUE.actionNames().forEach(actionName -> assertThat(CATALOGUE.action(actionName).orElseThrow().name()).isEqualTo(actionName));
        CATALOGUE.effectNames().forEach(effectName -> assertThat(CATALOGUE.effect(effectName).orElseThrow().name()).isEqualTo(effectName));
        assertThat(CATALOGUE.action("orbit-step")).isEmpty();
    }

    @Test
    void twoTypesWithOneNameAreAnError() {
        assertThatThrownBy(() -> Catalogue.of(List.of(Wait.INSTANCE, Wait.INSTANCE), List.of()))
                .hasMessage("two types named 'wait'");
    }

    @Test
    void aStartedThrowIsBoundAndBuildsItsActionInProgress() {
        BoundAction<?> bound = CATALOGUE.start(spec("throw", throwAt("{\"x\":5.0,\"y\":4.0}")), orbiter());
        assertThat(bound.action()).isInstanceOf(Throw.class);
        ActionInProgress actionInProgress = bound.inProgress(orbiter().entity(), 10.0, 7L);
        assertThat(actionInProgress.type()).isEqualTo("throw");
        assertThat(actionInProgress.start()).isEqualTo(10.0);
        assertThat(actionInProgress.end()).isEqualTo(12.0);
        assertThat(actionInProgress.timing()).isEqualTo(Timing.START);
        assertThat(actionInProgress.seq()).isEqualTo(7L);
        assertThat(actionInProgress.params()).isEqualTo(TestArea.object(throwAt("{\"x\":5.0,\"y\":4.0}")));
        assertThat(bound.onStart(orbiter())).extracting(EffectCall::type).containsExactly("line-attack");
    }

    @Test
    void anUnknownTypeIsInvalid() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("orbit-step", "{}"), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("type: unknown action 'orbit-step'");
    }

    @Test
    void aTypeNotInTheEntitysActionsIsInvalid() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("decay", "{\"duration\":1.0}"), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("decay: not in the entity's actions [step, wait, throw]");
        assertThatThrownBy(() -> CATALOGUE.listed(spec("decay", "{}"), orbiter().entity()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("decay: not in the entity's actions [step, wait, throw]");
    }

    @Test
    void listedChecksOnlyTheTypeNotTheParams() {
        assertThat(CATALOGUE.listed(spec("wait", "{}"), orbiter().entity())).isSameAs(Wait.INSTANCE);
        assertThatThrownBy(() -> CATALOGUE.listed(spec("orbit-step", "{}"), orbiter().entity()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("type: unknown action 'orbit-step'");
    }

    @Test
    void paramsThatDoNotDecodeNameTheField() {
        assertThatThrownBy(() -> CATALOGUE.start(spec("step", "{}"), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("step params at 'to': to: required");
        assertThatThrownBy(() -> CATALOGUE.start(spec("step", "{\"to\":{\"x\":1.0}}"), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("step params at 'to.y': y: required");
        assertThatThrownBy(() -> CATALOGUE.start(spec("wait", "{\"duration\":0.0}"), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessage("wait params: duration: must be > 0, got 0.0");
        assertThatThrownBy(() -> CATALOGUE.start(spec("wait", "{\"duration\":\"1.0\"}"), orbiter()))
                .isInstanceOf(InvalidAction.class)
                .hasMessageStartingWith("wait params at 'duration': ");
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

    @Test
    void aDurationThatIsNotPositiveAndFiniteIsInvalid() {
        Catalogue cat = Catalogue.of(List.of(new Instant()), List.of());
        Entity self = TestArea.orbiter();
        Actor actor = TestArea.actor(ORBITER, self.withActions(List.of("instant")), Map.of());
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
        assertThat(bound.onEnd(orbiter())).containsExactly(Destroy.INSTANCE.call(new Destroy.Params(ORBITER)));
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
        public double duration(Params params, Entity self) {
            return 0.0;
        }
    }
}
