package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.Range;
import java.util.List;
import java.util.Optional;

/**
 * {@code throw}: at its start, a {@code line-attack} at {@code target} with {@code item}, a throwable item the entity
 * carries (one of a stack), equipped or not. The target must be within the {@link Missile#range}, edge to edge, with
 * no wall or pillar between. The duration is {@link #THROW_TIME} divided by the {@code throwing} skill's factor.
 */
public final class Throw implements Action<Throw.Params> {

    public static final String NAME = Item.THROW;

    /** Seconds a throw takes the unpractised. */
    public static final double THROW_TIME = 2.0;

    /** Metres a throw reaches, before the thrower's attributes. */
    public static final double RANGE = 8.0;

    private final Effect<LineAttack.Params> lineAttack;

    public Throw(Effect<LineAttack.Params> lineAttack) {
        this.lineAttack = lineAttack;
    }

    public record Params(
            @JsonProperty(required = true) String item,
            @JsonProperty(required = true) String target) {
        public Params {
            Check.of("item").text(item);
            Check.of("target").text(target);
        }
    }

    /** The spec of a throw of {@code item} at {@code target}, which needs no collaborators: what a controller sends. */
    public static ActionSpec specFor(String item, String target) {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params(item, target)));
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, String self, AreaView areaView) {
        return MessageType.ATTACK.involving(areaView, self, params.target());
    }

    @Override
    public Timing timing() {
        return Timing.START;
    }

    @Override
    public double duration(Params params, Actor self) {
        return seconds(self.entity().affected(self.areaView().time()).skill(LineAttack.THROWING));
    }

    /** The seconds a throw takes at the {@code throwing} level {@code skill}, whatever is thrown. */
    static double seconds(double skill) {
        return THROW_TIME / MeleeAttack.skillFactor(skill);
    }

    @Override
    public void validate(Params params, Actor self) {
        Missile missile = Missile.of(self.areaView(), self.id(), params.item());
        if (self.entity().radius() == null) {
            throw new InvalidAction("actions: " + self.id() + " has no radius to throw from");
        }
        if (params.target().equals(self.id())) {
            throw new InvalidAction("target: an entity can't throw at itself");
        }
        if (!self.areaView().exists(params.target())) {
            throw new InvalidAction("target: no entity " + params.target() + " in the area");
        }
        Entity target = self.areaView().peek(params.target());
        if (target.radius() == null) {
            throw new InvalidAction("target: " + params.target() + " has no radius; only a circle can be thrown at");
        }
        new Reach(self.entity(), target).check(self.areaView(), missile.range());
    }

    @Override
    public List<Params> choices(Actor self) {
        List<String> targets = new Targets(self).ids();
        return self.areaView().itemsIn(self.id()).stream()
                .filter(item -> self.areaView().peekItem(item).throwable())
                .flatMap(item -> targets.stream().map(target -> new Params(item, target))).toList();
    }

    @Override
    public Optional<Range> range(Params params, Actor self) {
        return Optional.of(new Reach(self.entity(), self.areaView().peek(params.target()))
                .within(Missile.of(self.areaView(), self.id(), params.item()).range()));
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        return List.of(lineAttack.call(new LineAttack.Params(self.id(), params.target(), params.item())));
    }

    /** Described for the first throwable item {@code self} carries; without one, only what every throw is. */
    @Override
    public Description describe(Actor self) {
        return new Offence(Factors.of(self)).thrown(lineAttack.name());
    }
}
