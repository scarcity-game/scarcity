package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.TestArea;

/** The seed's projectile for tests: a pebble, which lands as a pebble or rubble. */
final class Projectiles {

    private Projectiles() {
    }

    static String pebbleJson() {
        return """
                {"state":{"prototype":"pebble"},"speed":6.0,
                 "damageRoll":{"mean":2.0,"sd":0.5,"min":0.5,"max":4.0},"p":0.5,
                 "item":{"prototype":"pebble"},"debris":{"prototype":"rubble"}}""";
    }

    static Projectile pebble() {
        return WorldJson.fromJson(TestArea.tree(pebbleJson()), Projectile.class);
    }
}
