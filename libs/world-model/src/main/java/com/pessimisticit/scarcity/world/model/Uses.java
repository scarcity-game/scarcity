package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What is {@code left} of an effect that is used up by {@code use}. */
public record Uses(@JsonProperty(required = true) Use use, @JsonProperty(required = true) double left) {

    public Uses {
        Check.of("use").required(use);
        Check.of("left").positive(left);
    }

    /** What uses an effect up. A rule asks a creature how many it has left ({@link Entity#left}) and spends them. */
    public enum Use {
        /** A blow or a throw that would hit it misses instead: one each. */
        @JsonProperty("dodge") DODGE(true),
        /** A strike of its that hits anyone hits every enemy in reach: one each that has more than one to hit. */
        @JsonProperty("cleave") CLEAVE(true),
        /** Physical damage its armour lets through is taken from this first: the hp of it. */
        @JsonProperty("absorb") ABSORB(false),
        /** An attack of its lands: one each. It only counts them. */
        @JsonProperty("land") LAND(true),
        /** A melee blow that costs it hp is answered with one of its own: one each. */
        @JsonProperty("swing-back") SWING_BACK(true),
        /** Damage that would leave it with no hp is negated: one each. */
        @JsonProperty("save-soul") SAVE_SOUL(true);

        private final boolean whole;

        Use(boolean whole) {
            this.whole = whole;
        }

        /** Whether it is spent one at a time, so a part of one is none yet. */
        boolean whole() {
            return whole;
        }
    }
}
