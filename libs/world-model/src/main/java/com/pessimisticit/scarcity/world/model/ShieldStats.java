package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * What an item does when held as a shield (docs/resources.md, "Armour"): its {@code evasion} bonus. Its holder's
 * evasion is multiplied by {@code 1 + evasion × (1 + soft(shields skill))} while it is equipped
 * (action-types.md, {@code melee-attack}). A design value, not varied when the item is made.
 *
 * @param evasion the bonus at no skill, above 0 (0.3: 30% harder to hit)
 */
public record ShieldStats(@JsonProperty(required = true) double evasion) {

    public ShieldStats {
        Check.positive(evasion, "evasion");
    }

    /** This with its evasion times {@code factor} (an item's {@link Quality}). */
    public ShieldStats scaled(double factor) {
        return new ShieldStats(evasion * factor);
    }
}
