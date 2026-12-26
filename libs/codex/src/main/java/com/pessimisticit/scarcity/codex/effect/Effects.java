package com.pessimisticit.scarcity.codex.effect;

import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.EffectKind;
import com.pessimisticit.scarcity.world.model.EffectTemplate;
import com.pessimisticit.scarcity.world.model.EffectTemplate.Supply;
import com.pessimisticit.scarcity.world.model.Span;
import com.pessimisticit.scarcity.world.model.Uses;
import java.util.Map;

/**
 * Every kind of effect that works on a creature for a while (docs/creatures.md, "Timed effects"), whatever gives it.
 * One that comes in levels is an {@link EffectKind}, and its level is how much of it there is; one that doesn't is the
 * template itself. A new kind is one constant here.
 */
public final class Effects {

    /** 1 hp a second or 1% of max hp a level, until it is whole. */
    public static final EffectKind REGENERATION = level ->
            EffectTemplate.mending("regeneration", level, new Amount(level, 0.01 * level), Span.untilWhole(30.0));

    /** One blow a level that would hit misses. */
    public static final EffectKind DODGING = level ->
            EffectTemplate.usedUp("dodging", level, Map.of(), new Supply(Uses.Use.DODGE, Amount.flat(level)),
                    Span.of(90.0));

    /** One strike a level hits every enemy in reach if it hits any. */
    public static final EffectKind CLEAVING = level ->
            EffectTemplate.usedUp("cleaving", level, Map.of(), new Supply(Uses.Use.CLEAVE, Amount.flat(level)),
                    Span.of(60.0));

    /** Twice as well aimed until one attack a level has landed. */
    public static final EffectKind ACCURACY = level -> EffectTemplate.usedUp("accuracy", level,
            Map.of(Capacity.ACCURACY, 2.0), new Supply(Uses.Use.LAND, Amount.flat(level)), Span.between(20.0, 90.0));

    /** Takes damage of 12% of max hp a level. */
    public static final EffectKind STONE_SHELL = level ->
            EffectTemplate.usedUp("stone-shell", level, Map.of(),
                    new Supply(Uses.Use.ABSORB, Amount.share(0.12 * level)), Span.of(60.0));

    /** What is left of a potion of healing once it has healed. */
    public static final EffectTemplate AFTER_HEALING = new EffectTemplate("healing", null, Map.of(), Amount.flat(0.5),
            null, Span.of(30.0));

    /** How much quicker haste makes everything: it takes 40% of the time. */
    private static final double HASTE_SPEED = 2.5;

    public static final EffectTemplate HASTE =
            EffectTemplate.changing("haste", Map.of(Capacity.SPEED, HASTE_SPEED), Span.of(40.0));

    /** Its speed is haste's, so the two together are no quicker than either. */
    public static final EffectTemplate BERSERK_RAGE = EffectTemplate.changing("berserk-rage",
            Map.of(Capacity.STRENGTH, 2.0, Capacity.SPEED, HASTE_SPEED), Span.whileFighting(30.0, 90.0));

    public static final EffectTemplate STEALTH =
            EffectTemplate.changing("stealth", Map.of(Capacity.STEP_NOISE, 0.1), Span.of(200.0));

    public static final EffectTemplate KEEN_EARS =
            EffectTemplate.changing("keen-ears", Map.of(Capacity.HEARING, 9.0), Span.of(300.0));

    public static final EffectTemplate EAGLE_EYES =
            EffectTemplate.changing("eagle-eyes", Map.of(Capacity.VISION, 1.5), Span.of(300.0));

    private Effects() {
    }
}
