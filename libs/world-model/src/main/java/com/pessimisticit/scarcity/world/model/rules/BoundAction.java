package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import tools.jackson.databind.node.ObjectNode;

/**
 * An action type with its decoded params, from {@link Catalogue#start} or
 * {@link Catalogue#resume}. The engine calls it without knowing either type.
 */
public record BoundAction<P extends Record>(Action<P> action, P params) {

    public BoundAction {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(params, "params");
    }

    public String name() {
        return action.name();
    }

    /** The action's tag in the log (docs/log.md, "Messages"). */
    public LogTag logTag(String self, AreaView areaView) {
        return action.logTag(params, self, areaView);
    }

    public Timing timing() {
        return action.timing();
    }

    /** How long it takes {@code self}, as quick as it is now. */
    public double duration(Actor self) {
        double usual = action.duration(params, self);
        return action.hastened() ? usual / self.quickness() : usual;
    }

    public boolean instant() {
        return action.instant();
    }

    public Applied apply(Actor self) {
        return action.apply(params, self);
    }

    public Optional<Motion> motion(Actor self) {
        return action.motion(params, self);
    }

    public boolean interruptible() {
        return action.interruptible();
    }

    public Applied interrupt(Actor self) {
        return action.interrupt(params, self);
    }

    public Progress progress(Actor self, double dt) {
        return action.progress(params, self, dt);
    }

    public List<EffectCall<?>> onStart(Actor self) {
        return action.onStart(params, self);
    }

    public List<EffectCall<?>> onEnd(Actor self) {
        return action.onEnd(params, self);
    }

    public ObjectNode paramsJson() {
        return WorldJson.MODEL.toObject(params);
    }

    /** The {@code action} key of an entity that starts this at {@code start}; {@code seq} may be null. */
    public ActionInProgress inProgress(Actor self, double start, Long seq) {
        return new ActionInProgress(name(), paramsJson(), start, start + duration(self), timing(), seq);
    }

    /** It as an option of {@code self}; empty when it can't start wherever that stands. */
    Optional<Option> option(Actor self) {
        ActionSpec actionSpec = new ActionSpec(name(), paramsJson());
        Range range = action.range(params, self).orElse(null);
        try {
            validate(self);
            return Optional.of(new Option(actionSpec, range, null));
        } catch (InvalidAction _) {
            return Optional.ofNullable(range).map(from -> new Option(actionSpec, from,
                    from.distance() > from.reach() ? Option.Refusal.TOO_FAR : Option.Refusal.IN_THE_WAY));
        }
    }

    void validate(Actor self) {
        action.validate(params, self);
    }
}
