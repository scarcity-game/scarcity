package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The toadstool: a {@link Fungus} of the {@link Aberration}. */
public final class Toadstool extends Fungus implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "toadstool";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b04a3a",
            "accent", "#e6d6b0",
            "detail", "#cbbfa6",
            "outline", "#1d120e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Toadstool() {
        super(PROTOTYPE, "toadstool");
    }

    /** The prototype: every toadstool of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Toadstool(), new Profile(4_000.0, 0.15, 6.0, 0.2, 5.0,
                new Attributes(1.2, 1.5, 1.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(1.1, DamageTypes.BLUDGEONING, 0.2, 1.3)),
                new Protection(0.3, 0.3, 0.6)),
                Map.entry("unarmed", 1.0));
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
