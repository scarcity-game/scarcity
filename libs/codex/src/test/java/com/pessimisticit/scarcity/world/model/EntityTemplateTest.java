package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** EntityTemplate: the name of a prototype, placed with {@code at}. */
class EntityTemplateTest {

    @Test
    void aTemplateRoundTripsAndPlacesAsAnIdleEntity() {
        EntityTemplate template = WorldJson.MODEL.fromJson("{\"prototype\":\"statue\"}", EntityTemplate.class);
        assertThat(WorldJson.MODEL.toJson(template)).isEqualTo("{\"prototype\":\"statue\"}");
        Entity entity = template.at(new Position(8.0, 4.0));
        assertThat(entity.position()).isEqualTo(new Position(8.0, 4.0));
        assertThat(entity.idle()).isTrue();
        assertThat(entity).isInstanceOf(Scenery.class);
        assertThat(WorldJson.MODEL.toTree(entity)).isEqualTo(Fixtures.tree("""
                {"resourceKind":"entity","entityKind":"fixed","prototype":"statue","name":"statue",\
                "position":{"x":8.0,"y":4.0},"mass":4071504.079052372,"material":"granite","radius":0.4,\
                "overlap":false,"damageable":false,"opaque":true,
                "appearance":{"category":"statue",\
                "colours":{"body":"#9a958c","accent":"#c8c4ba","detail":"#6e6a62","outline":"#231d17"},\
                "overlays":[],"equipment":[]}}"""));
    }

    @Test
    void aTemplateNamesAKnownPrototype() {
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"prototype\":\"dragon\"}", EntityTemplate.class))
                .hasMessageContaining("unknown prototype 'dragon'");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"prototype\":\"../statue\"}", EntityTemplate.class))
                .hasMessageContaining("not a prototype name");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{}", EntityTemplate.class))
                .hasMessage("EntityTemplate at 'prototype': prototype: required");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"prototype\":\"statue\",\"hp\":1.0}",
                EntityTemplate.class))
                .hasMessage("EntityTemplate at 'hp': hp: unknown key");
    }

    @Test
    void aPrototypeWithItsOwnClassReadsAsIt() {
        assertThat(Prototypes.standard().get("stairs-down")).isInstanceOf(Stairs.class);
        assertThat(((Stairs) Prototypes.standard().get("stairs-down")).leadsDown()).isTrue();
        assertThat(Prototypes.standard().get("stairs-up")).isInstanceOf(Stairs.class);
        assertThat(((Stairs) Prototypes.standard().get("stairs-up")).leadsDown()).isFalse();
        assertThat(Prototypes.standard().get("wall")).isInstanceOf(Fixed.class).isNotInstanceOf(Stairs.class);
        assertThat(Prototypes.standard().get("mouse")).isInstanceOf(Mob.class);
    }
}
