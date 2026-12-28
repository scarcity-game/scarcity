package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The game values of a mob class ({@link Species#profile}), in SI units (docs/creatures.md), named one by one with
 * {@link #builder}.
 *
 * @param challenge how hard it is for a character of its level: the hp a fight with it costs that character, in shares
 *     of its max hp for each kill. {@code libs/combat-sim} measures it and writes it here
 * @param body null when it leaves no corpse
 * @param bloodColor null when it doesn't bleed
 * @param naturalWeapon what it strikes with, unarmed
 * @param naturalProtection its hide, scales or chitin; null for none
 * @param regeneration the share of its max hp it regains each game second; null for the usual
 * @param regenerationWhenStruck the share of that a blow can't hold back; null for the usual
 * @param skills the skills it has discovered, each at its level, in the order they are varied when a mob is made
 */
public record SpeciesProfile(double mass, double speed, double vision, double radius, double hp,
        Attributes attributes, double challenge, List<String> actions, Body body, BloodColor bloodColor,
        WeaponStats naturalWeapon, Protection naturalProtection, Double regeneration,
        Double regenerationWhenStruck, Map<String, Double> skills) {

    /** Every value unset, except the actions of a mob that fights: {@code step}, {@code wait} and {@code strike}. */
    public static Builder builder() {
        return new Builder();
    }

    /** Names each value of a {@link SpeciesProfile}. */
    public static final class Builder {

        private double mass;
        private double speed;
        private double vision;
        private double radius;
        private double hp;
        private double level;
        private double challenge;
        private double strength;
        private double dexterity;
        private double intelligence;
        private List<String> actions;
        private Body body;
        private BloodColor bloodColor;
        private double naturalDamage;
        private DamageTypes naturalDamageTypes;
        private double naturalReach;
        private double naturalStrikeTime;
        private Protection naturalProtection;
        private Double regeneration;
        private Double regenerationWhenStruck;
        private final Map<String, Double> skills;

        private Builder() {
            this.challenge = Progression.EQUAL;
            this.actions = List.of("step", "wait", "strike");
            this.skills = new LinkedHashMap<>();
        }

        /** In grams. */
        public Builder mass(double grams) {
            this.mass = grams;
            return this;
        }

        /** In metres per second. */
        public Builder speed(double metresPerSecond) {
            this.speed = metresPerSecond;
            return this;
        }

        /** How far it sees, in metres. */
        public Builder vision(double metres) {
            this.vision = metres;
            return this;
        }

        /** In metres. */
        public Builder radius(double metres) {
            this.radius = metres;
            return this;
        }

        /** Its max hp. */
        public Builder hp(double points) {
            this.hp = points;
            return this;
        }

        /** Its level, which its home floor and the experience it is worth follow from. */
        public Builder level(double value) {
            this.level = value;
            return this;
        }

        /** Measured, never chosen: libs/combat-sim/README.md, "Regenerating"; unset, {@link Progression#EQUAL}. */
        public Builder challenge(double value) {
            this.challenge = value;
            return this;
        }

        public Builder strength(double value) {
            this.strength = value;
            return this;
        }

        public Builder dexterity(double value) {
            this.dexterity = value;
            return this;
        }

        public Builder intelligence(double value) {
            this.intelligence = value;
            return this;
        }

        /** The only actions it can take. */
        public Builder actions(String... names) {
            this.actions = List.of(names);
            return this;
        }

        /** What it leaves when it dies; unset, it leaves no corpse. */
        public Builder body(Body corpse) {
            this.body = corpse;
            return this;
        }

        /** Unset, it doesn't bleed. */
        public Builder bloodColor(BloodColor color) {
            this.bloodColor = color;
            return this;
        }

        /** The mean damage of its unarmed strike, and the shares of each type. */
        public Builder naturalDamage(double mean, DamageTypes types) {
            this.naturalDamage = mean;
            this.naturalDamageTypes = types;
            return this;
        }

        /** The reach of its unarmed strike, in metres. */
        public Builder naturalReach(double metres) {
            this.naturalReach = metres;
            return this;
        }

        /** How long its unarmed strike takes, in game seconds. */
        public Builder naturalStrikeTime(double seconds) {
            this.naturalStrikeTime = seconds;
            return this;
        }

        /** Its hide, scales or chitin; unset, it has none. */
        public Builder naturalProtection(Protection protection) {
            this.naturalProtection = protection;
            return this;
        }

        /** The share of its max hp it regains each game second; unset, {@link Progression#REGENERATION}. */
        public Builder regeneration(double share) {
            this.regeneration = share;
            return this;
        }

        /**
         * The share of its regeneration a blow can't hold back; unset, {@link Progression#REGENERATION_WHEN_STRUCK}.
         */
        public Builder regenerationWhenStruck(double share) {
            this.regenerationWhenStruck = share;
            return this;
        }

        /** One more skill it has discovered, at {@code skillLevel}. */
        public Builder skill(String name, double skillLevel) {
            this.skills.put(name, skillLevel);
            return this;
        }

        /** The profile; its unarmed strike has accuracy 1. */
        public SpeciesProfile build() {
            return new SpeciesProfile(mass, speed, vision, radius, hp,
                    new Attributes(level, strength, dexterity, intelligence), challenge, actions, body, bloodColor,
                    new WeaponStats(
                            "unarmed", naturalDamage, naturalDamageTypes, 1.0, naturalReach, naturalStrikeTime, 0.0),
                    naturalProtection, regeneration, regenerationWhenStruck,
                    Collections.unmodifiableMap(new LinkedHashMap<>(skills)));
        }
    }
}
