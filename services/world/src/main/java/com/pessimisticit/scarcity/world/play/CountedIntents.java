package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.Controller;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** {@link Intents} for the controllers: counts every one in {@code world.intents}, tagged by outcome. */
@Component
class CountedIntents {

    private final Intents intents;
    private final MeterRegistry meters;

    CountedIntents(Intents intents, MeterRegistry meters) {
        this.intents = intents;
        this.meters = meters;
    }

    /** {@link Intents#post}. */
    Intents.Advanced post(Controller caller, IntentRequest request) {
        return post(caller, request, Extras.NONE);
    }

    /** The same with {@code extras}; still one intent. */
    Intents.Advanced post(Controller caller, IntentRequest request, Extras extras) {
        try {
            Intents.Advanced advanced = intents.post(caller, request, extras);
            count("ok");
            return advanced;
        } catch (IntentRejected e) {
            count(e.reason().wireName());
            throw e;
        } catch (RuntimeException e) {
            count("error");
            throw e;
        }
    }

    /** {@link Intents#standing}: no intent, so it isn't counted. */
    Intents.Advanced standing(Controller caller, String entity, Long ifVersion) {
        return intents.standing(caller, entity, ifVersion);
    }

    /** One that couldn't be read. */
    void malformed() {
        count("malformed");
    }

    private void count(String outcome) {
        Counter.builder("world.intents").description("intents posted, by outcome").tag("outcome", outcome)
                .register(meters).increment();
    }
}
