package com.pessimisticit.scarcity.world.model;

/**
 * A game's {@code owner} (docs/resources.md, "Game status"; #572): the user who made it, by the {@code sub} and
 * {@code username} of their token when they did. The username is kept so a list of games can name the owner
 * without asking auth; it is the name they had then.
 */
public record Owner(String sub, String username) {

    public Owner {
        Check.text(sub, "owner.sub");
        Check.text(username, "owner.username");
    }
}
