package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageType;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import java.util.Arrays;
import java.util.List;

/**
 * What keeps a creature from being hurt (docs/actions.md, "Sheet").
 *
 * @param evasion what a striker's accuracy is weighed against
 * @param shield what its shields multiply that evasion by, their only effect on a blow beside their armour; absent
 *     when it holds none
 * @param pieces the armour it wears, shields included, in the order it holds them
 * @param mitigation by damage type
 */
public record Defence(Breakdown evasion, @JsonInclude(JsonInclude.Include.NON_NULL) Breakdown shield,
        List<Piece> pieces, List<Mitigation> mitigation) {

    /** The hp of the blow each {@link Mitigation} is worked through for. */
    static final double STATED_BLOW = 10.0;

    /** A piece worn: its armour counts for the share {@code coverage} of the body it covers. */
    public record Piece(String name, Protection protection, double coverage) {
    }

    /**
     * A blow of {@code blow} hp, all of it {@code damageType}, against this creature.
     *
     * @param armour its armour against that type
     * @param stopped the hp of it the armour stops
     */
    public record Mitigation(String damageType, Breakdown armour, double blow, Breakdown stopped) {
    }

    static Defence of(Factors factors) {
        List<Piece> pieces = factors.equipped().stream().filter(item -> item.armour() != null)
                .map(Defence::piece).toList();
        return new Defence(evasion(factors), factors.worn().shield() > 0.0 ? factors.shield() : null, pieces,
                Arrays.stream(DamageType.values()).map(type -> mitigation(factors, type)).toList());
    }

    private static Piece piece(Equippable item) {
        ArmourStats armour = item.armour();
        return new Piece(item.name(), armour.protection(), armour.coverage());
    }

    private static Breakdown evasion(Factors factors) {
        Entity entity = factors.entity();
        Breakdown evasion = Breakdown.of("size", size(entity));
        if (entity.attributes() != null) {
            evasion = evasion.with(Operation.MULTIPLY, StatEffects.DEXTERITY, factors.dexterity());
        }
        evasion = factors.withSkill(evasion, Operation.MULTIPLY, MeleeAttack.DODGING);
        if (factors.worn().shield() > 0.0) {
            evasion = evasion.with(Operation.MULTIPLY, "shields", factors.shield());
        }
        if (entity.speed() == null) {
            evasion = evasion.with(Operation.MULTIPLY, "immobile", factors.evasion().mobility());
        }
        if (entity.attributes() != null && factors.worn().kilograms() > 0.0) {
            evasion = evasion.with(Operation.DIVIDE, "encumbrance", factors.encumbrance());
        }
        return factors.affected(evasion, Operation.MULTIPLY, Capacity.EVASION).totalling(factors.evasion().value());
    }

    private static Breakdown size(Entity entity) {
        return entity.radius() == null ? Breakdown.of(Breakdown.ONE, 1.0)
                : Breakdown.of("reference-radius", MeleeAttack.REFERENCE_RADIUS)
                        .with(Operation.DIVIDE, "radius", entity.radius())
                        .with(Operation.POWER, "exponent", MeleeAttack.SIZE_POWER);
    }

    private static Mitigation mitigation(Factors factors, DamageType type) {
        Protection protection = factors.entity() instanceof Creature creature ? creature.protectionAt(factors.time())
                : Protection.NONE;
        Breakdown armour = armour(factors, type).totalling(protection.of(type));
        Breakdown divisor = Breakdown.of(Breakdown.ONE, 1.0)
                .with(Operation.ADD, "armour", armour.softened(Damage.ARMOUR_K))
                .totalling(Damage.divisor(armour.value()));
        double taken = Damage.taken(STATED_BLOW, only(type), protection);
        Breakdown stopped = Breakdown.of("blow", STATED_BLOW).with(Operation.SUBTRACT, "taken",
                Breakdown.of("blow", STATED_BLOW).with(Operation.DIVIDE, "armour", divisor).totalling(taken));
        return new Mitigation(type.key(), armour, STATED_BLOW, stopped);
    }

    /** Its hide, scales or chitin, what each piece it wears adds, and what works on it for a while. */
    private static Breakdown armour(Factors factors, DamageType type) {
        Protection natural = factors.entity() instanceof Creature creature ? creature.naturalProtection() : null;
        Breakdown armour = Breakdown.of("natural-armour", natural == null ? 0.0 : natural.of(type));
        for (Equippable item : factors.equipped()) {
            if (item.armour() != null) {
                Breakdown piece = Breakdown.of("protection", item.armour().protection().of(type))
                        .with(Operation.MULTIPLY, "coverage", item.armour().coverage());
                armour = armour.with(Operation.ADD, Factors.ITEM, item.name(),
                        piece.totalling(item.protection().of(type)));
            }
        }
        return factors.affected(armour, Capacity.PROTECTION.operation(), Capacity.PROTECTION);
    }

    private static DamageTypes only(DamageType type) {
        return switch (type) {
            case SLASHING -> DamageTypes.SLASHING;
            case PIERCING -> DamageTypes.PIERCING;
            case BLUDGEONING -> DamageTypes.BLUDGEONING;
        };
    }
}
