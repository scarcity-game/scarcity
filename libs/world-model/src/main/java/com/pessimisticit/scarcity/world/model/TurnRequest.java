package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * The body world POSTs to an intelligence service's {@code /turn} (docs/actions.md, "Intelligence
 * services"): the turn, and everything the service may know to decide it. Keys it doesn't
 * know are ignored, as in {@link Memory}; not those of the entities, cells and factions in it.
 *
 * @param area the area the entity is in
 * @param entity the entity whose turn it is
 * @param version the entity's version the turn is for; the answer is applied with it as {@code ifVersion}
 * @param since the game time the entity became idle
 * @param range how far the context reaches from {@code self}'s position, in metres
 * @param self the entity as world holds it
 * @param entities the other entities in range that {@code self} perceives ({@code rules.Sight}), and
 *     the walls of the cells in range, unresolved
 * @param cells the cells whose polygon comes within {@code range} of {@code self}'s position
 * @param factions the faction relations of the area's game ({@link Game#relations()}); absent reads as
 *     none, every faction neutral
 * @param memory what the entity remembers, this turn's look round included; absent reads as nothing
 * @param passage the area's {@link Area#passage}, which a body wider than it plans its way by; null when it has none
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TurnRequest(
        @JsonProperty(required = true) String area,
        @JsonProperty(required = true) String entity,
        @JsonProperty(required = true) long version,
        @JsonProperty(required = true) double since,
        @JsonProperty(required = true) double range,
        @JsonProperty(required = true) Entity self,
        @JsonProperty(required = true) List<Entity> entities,
        @JsonProperty(required = true) List<Cell> cells,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, Faction> factions,
        Memory memory,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double passage) {

    public TurnRequest {
        Check.text(area, "area");
        Check.text(entity, "entity");
        Check.nonNegative(since, "since");
        Check.nonNegative(range, "range");
        Check.required(self, "self");
        if (!self.id().equals(entity)) {
            throw new IllegalArgumentException("self: is " + self.id() + ", not the turn's entity " + entity);
        }
        entities = List.copyOf(Check.required(entities, "entities"));
        cells = List.copyOf(Check.required(cells, "cells"));
        factions = factions == null ? Map.of() : Factions.checked(factions);
        memory = memory == null ? Memory.NONE : memory;
    }

    /** Every value unset, except that nothing is in range or remembered and every faction is neutral. */
    public static Builder builder() {
        return new Builder();
    }

    /** Names each value of a {@link TurnRequest}; {@link #build} checks them. */
    public static final class Builder {

        private String area;
        private String entity;
        private long version;
        private double since;
        private double range;
        private Entity self;
        private List<Entity> entities;
        private List<Cell> cells;
        private Map<String, Faction> factions;
        private Memory memory;
        private Double passage;

        private Builder() {
            this.entities = List.of();
            this.cells = List.of();
            this.factions = Map.of();
            this.memory = Memory.NONE;
        }

        /** The id of the area the entity is in. */
        public Builder area(String id) {
            this.area = id;
            return this;
        }

        /** The id of the entity whose turn it is. */
        public Builder entity(String id) {
            this.entity = id;
            return this;
        }

        /** The entity's version the turn is for. */
        public Builder version(long value) {
            this.version = value;
            return this;
        }

        /** The game time the entity became idle. */
        public Builder since(double gameTime) {
            this.since = gameTime;
            return this;
        }

        /** How far the context reaches from the entity, in metres. */
        public Builder range(double metres) {
            this.range = metres;
            return this;
        }

        /** The entity whose turn it is, as world holds it. */
        public Builder self(Entity value) {
            this.self = value;
            return this;
        }

        /** The other entities it is told of; unset, none. */
        public Builder entities(List<Entity> others) {
            this.entities = others;
            return this;
        }

        /** The cells in range; unset, none. */
        public Builder cells(List<Cell> inRange) {
            this.cells = inRange;
            return this;
        }

        /** The faction relations of the area's game; unset, none: every faction neutral. */
        public Builder factions(Map<String, Faction> relations) {
            this.factions = relations;
            return this;
        }

        /** What the entity remembers, this turn's look round included; unset, nothing. */
        public Builder memory(Memory remembered) {
            this.memory = remembered;
            return this;
        }

        /** The area's passage, in metres; unset, none. */
        public Builder passage(Double radius) {
            this.passage = radius;
            return this;
        }

        /**
         * The request.
         *
         * @throws IllegalArgumentException if a value is missing or wrong, naming it
         */
        public TurnRequest build() {
            return new TurnRequest(area, entity, version, since, range, self, entities, cells, factions, memory, passage);
        }
    }
}
