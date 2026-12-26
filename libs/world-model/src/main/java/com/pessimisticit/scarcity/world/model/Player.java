package com.pessimisticit.scarcity.world.model;

/**
 * A character a user plays. One made by character generation (docs/creatures.md, "Characters") has its race as its
 * {@code prototype} and names its {@code characterClass} and {@code background}; both are absent on one made
 * otherwise.
 */
@StoredResource
public final class Player extends Creature {

    private String characterClass;

    private String background;

    /** For Jackson. */
    private Player() {
    }

    public Player(String prototype, String name) {
        super(prototype, name);
        validate();
    }

    /** One of body {@code category} ({@link Category}), as a race makes it. */
    public Player(String prototype, String name, String category) {
        super(prototype, name, category);
        validate();
    }

    /** The name of the character class it was made with; null when it wasn't made by character generation. */
    public String characterClass() {
        return characterClass;
    }

    /** The name of the background it was made with; null when it wasn't made by character generation. */
    public String background() {
        return background;
    }

    /** The same player made with this class and background. */
    public Player withCharacter(String newCharacterClass, String newBackground) {
        Player copy = copy();
        copy.characterClass = Check.of("characterClass").text(newCharacterClass);
        copy.background = Check.of("background").text(newBackground);
        return copy;
    }

    @Override
    public EntityKind entityKind() {
        return EntityKind.PLAYER;
    }

    @Override
    public String side() {
        return Factions.PLAYER;
    }

    /** A player keeps its area running. */
    @Override
    public boolean occupies() {
        return true;
    }

    /** Whether a user plays it as their character: what the user is shown is what it perceives. */
    public boolean usersCharacter() {
        return controller() instanceof Controller.User;
    }
}
