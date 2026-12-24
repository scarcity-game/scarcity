package com.pessimisticit.scarcity.world.model;

/**
 * What each new character level adds to a creature's attributes (docs/creatures.md, "Attributes and factions"):
 * {@code strength}, {@code dexterity} and {@code intelligence}, each a float >= 0. A character's race gives them; a
 * creature without them gains no attributes when it levels.
 */
public record AttributeGains(double strength, double dexterity, double intelligence) {

    public AttributeGains {
        Check.nonNegative(strength, "attributeGains.strength");
        Check.nonNegative(dexterity, "attributeGains.dexterity");
        Check.nonNegative(intelligence, "attributeGains.intelligence");
    }

    /** {@code attributes} one character level on: each attribute plus its gain, the level unchanged. */
    public Attributes added(Attributes attributes) {
        return new Attributes(attributes.level(), attributes.strength() + strength,
                attributes.dexterity() + dexterity, attributes.intelligence() + intelligence);
    }
}
