package com.pessimisticit.scarcity.controller;

/** How a turn ended: the {@code outcome} tag of {@code <principal>.intents}. */
public enum Outcome {
    /** A drawn choice's plan was answered. */
    OK("ok"),
    /** 400: the request isn't a turn. */
    INVALID("invalid"),
    /** No choice is feasible and the entity can't wait. */
    UNAVAILABLE("unavailable"),
    /** No choice is feasible, so the answer was a wait that passes the turn. */
    FALLBACK("fallback"),
    /** The caller was refused: it isn't world, or its token can't be verified. */
    DENIED("denied"),
    /** The turn failed. */
    ERROR("error");

    private final String tag;

    Outcome(String tag) {
        this.tag = tag;
    }

    public String tag() {
        return tag;
    }
}
