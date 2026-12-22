package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The gazer: an {@link Eye} of the {@link Aberration}. */
public final class Gazer extends Eye implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "gazer";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a5a9a",
            "accent", "#f0e060",
            "detail", "#54386a",
            "outline", "#160e1c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Gazer() {
        super(PROTOTYPE, "gazer");
    }

    /** The prototype: every gazer of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Gazer(), new Profile(15_000.0, 0.5, 14.0, 0.4, 28.0,
                new Attributes(8.0, 3.0, 6.0, 9.0),
                FIGHTER, null, null,
                naturalWeapon(4.0, new DamageTypes(0.0, 0.5, 0.5), 0.3, 1.1)),
                new Protection(2.0, 2.0, 2.0)),
                Map.entry("unarmed", 5.0),
                Map.entry("dodging", 3.0));
    }

    @Override
    protected String intelligence() {
        return BRAWLER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
