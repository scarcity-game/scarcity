package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Ageable;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.Optional;

/**
 * {@code next-stage}: moves {@code target}, something that ages ({@link Ageable}), on to its next
 * stage under {@link Ageing}: it becomes that prototype, keeping its id, position and keys, and if
 * the new stage ages too, its wait is drawn and its {@code age} started ({@link Ageing#start}). A
 * stage with no next (a rotten corpse with no bones) destroys it. A target that is gone, doesn't
 * age, or is at a stage that lasts is skipped.
 */
public final class NextStage implements Effect<NextStage.Params> {

    public static final NextStage INSTANCE = new NextStage();

    private NextStage() {
    }

    public record Params(@JsonProperty(required = true) String target) {
        public Params {
            Check.of("target").text(target);
        }
    }

    /** {@code into} is null when the target is gone; {@code lasts} (s) is null when its new stage is for good. */
    public record Result(String from, String into, Double lasts) {
    }

    /** The result when there was nothing to age. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "next-stage";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return new LogTag(MessageType.EVENT, Age.LEVEL);
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        String id = params.target();
        Entity target = ctx.exists(id) ? ctx.peek(id) : null;
        if (!(target instanceof Ageable ageable)) {
            ctx.result(new Skipped(target == null ? "gone" : "doesn't age"));
            return;
        }
        Optional<Ageing> ageing = Ageing.of(ageable.prototype());
        if (ageing.isEmpty()) {
            ctx.result(new Skipped("lasts"));
            return;
        }
        String next = ageable.nextStage(ageing.get().into());
        if (next == null) {
            ctx.destroy(id);
            ctx.result(new Result(ageable.prototype(), null, null));
            return;
        }
        ctx.update(id, entity -> ((Ageable) entity).atStage(next));
        Optional<Ageing> nextAgeing = Ageing.of(next);
        Double wait = null;
        if (nextAgeing.isPresent()) {
            wait = nextAgeing.get().start(ctx, id);
        }
        ctx.result(new Result(ageable.prototype(), next, wait));
    }
}
