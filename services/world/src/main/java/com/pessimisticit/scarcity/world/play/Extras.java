package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.model.Mind;

/**
 * What an intent's advance goes by besides the intent.
 *
 * @param mind what an intelligence service answered to keep in mind, with the intent; null for none
 * @param own the turns the caller has decided on beforehand; {@link Decider#NONE}: the advance stops at its next
 */
record Extras(Mind mind, Decider own) {

    static final Extras NONE = new Extras(null, Decider.NONE);
}
