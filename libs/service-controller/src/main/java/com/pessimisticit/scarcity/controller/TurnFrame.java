package com.pessimisticit.scarcity.controller;

/** The turn: {@code entity} is up in {@code area} at {@code version} since game time {@code since}. */
public record TurnFrame(String area, String entity, long version, double since) {
}
