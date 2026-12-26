package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** EntityTemplate: the name of a prototype, placed with {@code at}. */
class EntityTemplateTest {

    @Test
    void aTemplateRoundTripsAndPlacesAsAnIdleEntity() {
        EntityTemplate template = WorldJson.MODEL.fromJson("{\"prototype\":\"pebble\"}", EntityTemplate.class);
        assertThat(WorldJson.MODEL.toJson(template)).isEqualTo("{\"prototype\":\"pebble\"}");
        Entity entity = template.at(new Position(8.0, 4.0));
        assertThat(entity.position()).isEqualTo(new Position(8.0, 4.0));
        assertThat(entity.idle()).isTrue();
        assertThat(entity).isInstanceOf(Mob.class);
        assertThat(WorldJson.MODEL.toTree(entity)).isEqualTo(Fixtures.tree("""
                {"resourceKind":"entity","entityKind":"mob","prototype":"pebble","name":"pebble",\
                "position":{"x":8.0,"y":4.0},"mass":30.0,"speed":6.0,"radius":0.015,"overlap":true,"damageable":false,\
                "stepReach":30.0,
                "appearance":{"category":"stone",\
                "colours":{"body":"#8d8a84","accent":"#b4b0a8","detail":"#5f5c57","outline":"#26231f"},\
                "overlays":[],"equipment":[]}}"""));
    }

    @Test
    void aTemplateNamesAKnownPrototype() {
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"prototype\":\"dragon\"}", EntityTemplate.class))
                .hasMessageContaining("unknown prototype 'dragon'");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"prototype\":\"../pebble\"}", EntityTemplate.class))
                .hasMessageContaining("not a prototype name");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{}", EntityTemplate.class))
                .hasMessage("EntityTemplate at 'prototype': prototype: required");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"prototype\":\"pebble\",\"hp\":1.0}",
                EntityTemplate.class))
                .hasMessage("EntityTemplate at 'hp': hp: unknown key");
    }

    @Test
    void aPrototypeWithItsOwnClassReadsAsIt() {
        assertThat(Prototypes.standard().get("stairs-down")).isInstanceOf(Stairs.class);
        assertThat(((Stairs) Prototypes.standard().get("stairs-down")).leadsDown()).isTrue();
        assertThat(Prototypes.standard().get("stairs-up")).isInstanceOf(Stairs.class);
        assertThat(((Stairs) Prototypes.standard().get("stairs-up")).leadsDown()).isFalse();
        assertThat(Prototypes.standard().get("pillar")).isInstanceOf(Fixed.class).isNotInstanceOf(Stairs.class);
        assertThat(Prototypes.standard().get("mouse")).isInstanceOf(Mob.class);
    }
}
