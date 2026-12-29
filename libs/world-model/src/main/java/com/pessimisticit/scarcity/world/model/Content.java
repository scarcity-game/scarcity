package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.character.Background;
import com.pessimisticit.scarcity.world.model.character.CharacterClass;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.character.Race;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.EnchantmentKind;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.ServiceLoader;

/**
 * The game's content: every species, every item class, the races, classes and backgrounds of characters, the
 * dungeon's branches, and the data files (kits, factions, appearances). The model never names a piece of it;
 * {@code libs/codex} provides the one implementation, found with {@link ServiceLoader} like the catalogue finds rules
 * by name ({@link #get()}).
 */
public interface Content {

    /** A blank of every species (a mob class), in the order every draw over them uses; each prototype once. */
    List<Species> species();

    /** A blank of every item class, made afresh and not checked yet; each prototype once. */
    List<Item> items();

    /** Every race a character may be ({@link Characters}), the default first; each name once. */
    List<Race> races();

    /** Every class a character may be ({@link Characters}), the default first; each name once. */
    List<CharacterClass> characterClasses();

    /** Every background a character may have ({@link Characters}), the default first; each name once. */
    List<Background> backgrounds();

    /** Every kind of enchantment an item may be found with, in the order a draw over them uses. */
    List<EnchantmentKind> enchantments();

    /** Every kind of enchantment a mob may have of its own, in the order a draw over them uses. */
    List<MobEnchantment> mobEnchantments();

    /** Every branch of the dungeon; each name once. */
    List<DungeonBranch> branches();

    /**
     * The data file {@code path} of this content (from the classpath root: {@code /kits.json}) read as a
     * {@code type}, by the rules of {@link WorldJson#fromJson}.
     *
     * @throws IllegalStateException if there is no such file
     */
    default <T> T read(String path, Class<T> type) {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing content file " + path);
            }
            return WorldJson.MODEL.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), type);
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    /**
     * The content on the classpath, found once.
     *
     * @throws IllegalStateException if there is none or more than one (add {@code libs/codex} to the dependencies)
     */
    static Content get() {
        return Holder.CONTENT;
    }

    /** Looks the content up on first use, so a class that never asks for it loads without it. */
    final class Holder {
        private static final Content CONTENT = find();

        private Holder() {
        }
    }

    private static Content find() {
        Iterator<Content> found = ServiceLoader.load(Content.class).iterator();
        if (!found.hasNext()) {
            throw new IllegalStateException(
                    "no game content on the classpath: add libs/codex (a " + Content.class.getName() + " service)");
        }
        Content content = found.next();
        if (found.hasNext()) {
            throw new IllegalStateException("more than one game content on the classpath");
        }
        return content;
    }
}
