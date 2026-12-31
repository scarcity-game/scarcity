package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The answers to damage there are, in the order they are asked. */
final class Answers {

    /** Everything in the "Answers to damage" table of docs/action-types.md. */
    static final Answers STANDARD = new Answers(List.of(new SaveSoul(), new SwingBack()));

    private final List<Answer> all;

    Answers(List<Answer> all) {
        this.all = List.copyOf(all);
    }

    /** An answer that sets {@code call} off. */
    record Retort(Answer answer, EffectCall<?> call) {
    }

    /** The first that {@code wearer} has a charge for that negates damage which would leave it with {@code hpAfter}. */
    Optional<Answer> negating(Entity wearer, double hpAfter, double time) {
        return all.stream().filter(answer -> answer.negates(hpAfter) && charged(wearer, answer, time)).findFirst();
    }

    /** What those {@code wearer} has a charge for set off after a melee blow by {@code striker}, which may be gone. */
    List<Retort> retorts(Entity wearer, String striker, AreaView areaView, Effect<Damage.Params> damage) {
        if (!areaView.exists(striker)) {
            return List.of();
        }
        Entity by = areaView.peek(striker);
        List<Retort> retorts = new ArrayList<>();
        for (Answer answer : all) {
            if (charged(wearer, answer, areaView.time())) {
                answer.retort(wearer, by, areaView, damage)
                        .ifPresent(call -> retorts.add(new Retort(answer, call)));
            }
        }
        return retorts;
    }

    private static boolean charged(Entity wearer, Answer answer, double time) {
        return wearer.left(answer.use(), time) >= 1.0;
    }
}
