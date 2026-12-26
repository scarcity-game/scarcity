package com.pessimisticit.scarcity.resourcemodel;

/** Gets the batches of the areas a {@link ChangeSubscriber} listens to. */
@FunctionalInterface
public interface ChangeListener {

    void onBatch(ChangeBatch changeBatch);
}
