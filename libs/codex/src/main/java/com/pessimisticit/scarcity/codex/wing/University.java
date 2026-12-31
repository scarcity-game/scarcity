package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Scholars who read too long, and what they called up and could not send back: jewellery and potions among the books.
 */
public final class University extends Wing {

    public University() {
        super("magical university", Set.of(8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "mad-scholar", "gazer", "elder-gazer", "greater-demon", "magister", "tyrant-gazer"),
                Rarity.UNCOMMON, List.of(
                        "wraith", "wight", "lesser-demon", "black-pudding", "dread-wraith", "soul-reaper",
                        "abyssal-ooze", "pit-fiend"),
                Rarity.RARE, List.of(
                        "floating-eye", "imp", "ghost"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "dirk", "cloak", "quarterstaff", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "copper-ring", "copper-bracelet", "amulet", "rapier", "potion-of-accuracy",
                        "potion-of-haste", "potion-of-eagle-eyes", "potion-of-keen-ears", "potion-of-regeneration"),
                Rarity.RARE, List.of(
                        "potion-of-experience", "potion-of-life"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 2.0, "hexagons", 2.0, "rhombille", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("marble", "limestone", "oak");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.FLAGSTONE);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.BOOKCASE),
                Rarity.UNCOMMON, List.of(Scenery.STATUE, Scenery.CANDLES, Scenery.WITCH_LIGHT, Scenery.WALL_LAMP));
    }
}
