package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice;
import org.springframework.stereotype.Component;

/** {@code strike} the nearest creature it is hostile to, whenever that is in reach ({@link Prey#inReach}). */
@Component
public final class StrikeChoice implements Choice {

    @Override
    public String name() {
        return Strike.NAME;
    }

    @Override
    public Plan plan(Situation situation) {
        return new Prey(situation).inReach().map(prey -> Plan.of(Strike.specFor(prey.id())))
                .orElseGet(() -> Plan.none("nobody to strike in reach"));
    }
}
