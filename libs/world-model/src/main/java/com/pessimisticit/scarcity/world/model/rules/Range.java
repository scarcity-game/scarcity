package com.pessimisticit.scarcity.world.model.rules;

/**
 * How far what an action is aimed at is from its entity now, and how far is near enough, both in metres as the action's
 * own start rule measures them.
 */
public record Range(double distance, double reach) {
}
