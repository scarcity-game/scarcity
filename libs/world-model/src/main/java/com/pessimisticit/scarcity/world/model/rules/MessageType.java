package com.pessimisticit.scarcity.world.model.rules;

import java.util.Arrays;
import java.util.Locale;

/**
 * What a message is about (docs/log.md, "Messages"), with its category and its levels: {@link #tag()} at its level,
 * {@link #involving} at its played level when an entity a user plays takes part. Each action and effect type names
 * its own in {@code logTag}; the web client colours messages by type.
 */
public enum MessageType {
    /** Anything that happens with no type of its own, and an old entry stored without one. */
    EVENT(MessageCategory.GAME, 2),
    MOVEMENT(MessageCategory.GAME, 3),
    WAIT(MessageCategory.GAME, 1),
    /** An {@code intent} entry, whoever sent it. */
    INTENT(MessageCategory.GAME, 4),
    /** Bookkeeping: {@code queue} and {@code catch-up}. */
    TURN(MessageCategory.GAME, 0),
    SNAPSHOT(MessageCategory.GAME, 0),
    /** A blow or a shot: strike, melee-attack, throw, line-attack. */
    ATTACK(MessageCategory.GAME, 5, 7),
    DAMAGE(MessageCategory.GAME, 5, 7),
    /** Something with hp destroyed. */
    DEATH(MessageCategory.GAME, 6, 9),
    /** Experience shared out after a kill: experience. */
    EXPERIENCE(MessageCategory.GAME, 3, 6),
    /** A creature reaching a new character level: level-up. */
    LEVEL_UP(MessageCategory.GAME, 5, 9),
    /** A creature finding a skill, and spending skill points on one: discover-skill, train, raise-skill. */
    SKILL(MessageCategory.GAME, 4, 8),
    /** Picking up, dropping, equipping and unequipping an item: pick-up, take, drop, equip, unequip. */
    ITEM(MessageCategory.GAME, 2, 5),
    /**
     * A noise, and a user's creature hearing one, at the played level when it doesn't see what made it: noise, hear.
     */
    NOISE(MessageCategory.GAME, 2, 7);

    private final MessageCategory category;
    private final int level;
    private final int playedLevel;

    MessageType(MessageCategory category, int level) {
        this(category, level, level);
    }

    MessageType(MessageCategory category, int level, int playedLevel) {
        this.category = category;
        this.level = level;
        this.playedLevel = playedLevel;
    }

    public MessageCategory category() {
        return category;
    }

    /** Its name in a message body. */
    public String wire() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** This type at its level. */
    public LogTag tag() {
        return new LogTag(this, level);
    }

    /**
     * This type at its played level when any of {@code ids} is an entity a user plays ({@link AreaView#playedByUser}),
     * else at its level. A null id counts as no one.
     */
    public LogTag involving(AreaView areaView, String... ids) {
        boolean user = Arrays.stream(ids).anyMatch(id -> id != null && areaView.playedByUser(id));
        return new LogTag(this, user ? playedLevel : level);
    }
}
