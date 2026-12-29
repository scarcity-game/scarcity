package com.pessimisticit.scarcity.codex;

import com.pessimisticit.scarcity.codex.character.Adventurer;
import com.pessimisticit.scarcity.codex.character.Fighter;
import com.pessimisticit.scarcity.codex.character.Human;
import com.pessimisticit.scarcity.codex.effect.Enchantments;
import com.pessimisticit.scarcity.codex.effect.MobEnchantments;
import com.pessimisticit.scarcity.codex.item.ItemList;
import com.pessimisticit.scarcity.codex.mob.MainDungeon;
import com.pessimisticit.scarcity.codex.mob.SpeciesList;
import com.pessimisticit.scarcity.codex.wing.BeastCave;
import com.pessimisticit.scarcity.codex.wing.FiendPit;
import com.pessimisticit.scarcity.codex.wing.Fortress;
import com.pessimisticit.scarcity.codex.wing.GladiatorsTomb;
import com.pessimisticit.scarcity.codex.wing.Graveyard;
import com.pessimisticit.scarcity.codex.wing.OrcBarracks;
import com.pessimisticit.scarcity.codex.wing.Restlessness;
import com.pessimisticit.scarcity.codex.wing.Swamp;
import com.pessimisticit.scarcity.codex.wing.Torment;
import com.pessimisticit.scarcity.codex.wing.TrashPit;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.character.Background;
import com.pessimisticit.scarcity.world.model.character.CharacterClass;
import com.pessimisticit.scarcity.world.model.character.Race;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.EnchantmentKind;
import java.util.List;

/**
 * The game's content, found by the model through {@link java.util.ServiceLoader} ({@link Content}): every species
 * ({@link SpeciesList}) and item class ({@link ItemList}), the characters' races, classes and backgrounds (one so
 * far each: {@link Human}, {@link Fighter}, {@link Adventurer}), the dungeon's branches ({@link MainDungeon} and its
 * wings), and the
 * data files in this module's resources ({@code kits.json}, {@code factions.json}, {@code appearances.json}).
 */
public final class Codex implements Content {

    @Override
    public List<Species> species() {
        return new SpeciesList().all();
    }

    @Override
    public List<Item> items() {
        return new ItemList().all();
    }

    @Override
    public List<Race> races() {
        return List.of(new Human());
    }

    @Override
    public List<CharacterClass> characterClasses() {
        return List.of(new Fighter());
    }

    @Override
    public List<Background> backgrounds() {
        return List.of(new Adventurer());
    }

    @Override
    public List<EnchantmentKind> enchantments() {
        return new Enchantments().all();
    }

    @Override
    public List<MobEnchantment> mobEnchantments() {
        return new MobEnchantments().all();
    }

    @Override
    public List<DungeonBranch> branches() {
        return List.of(new MainDungeon(), new OrcBarracks(), new Graveyard(), new BeastCave(), new FiendPit(),
                new Swamp(), new Fortress(), new Restlessness(), new Torment(), new GladiatorsTomb(),
                new TrashPit());
    }
}
