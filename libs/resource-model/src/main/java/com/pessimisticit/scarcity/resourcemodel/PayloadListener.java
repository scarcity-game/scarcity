package com.pessimisticit.scarcity.resourcemodel;

/** Gets the payloads of a named channel a {@link ChangeSubscriber} is subscribed to. */
@FunctionalInterface
public interface PayloadListener {

    void onPayload(String payload);
}
