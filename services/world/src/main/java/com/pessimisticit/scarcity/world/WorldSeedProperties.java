package com.pessimisticit.scarcity.world;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code world.seed}: whether world seeds the dive game at startup when it is missing
 * (libs/world-seed). On by default; off in k8s (#581), where users make
 * their own games and a seeded one, owned by nobody, could never be abandoned.
 */
@ConfigurationProperties("world.seed")
public record WorldSeedProperties(@DefaultValue("true") boolean enabled) {
}
