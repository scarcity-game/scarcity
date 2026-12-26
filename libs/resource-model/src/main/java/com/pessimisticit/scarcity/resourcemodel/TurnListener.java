package com.pessimisticit.scarcity.resourcemodel;

/** Gets every area's turn notices from a {@link ChangeSubscriber}. */
@FunctionalInterface
public interface TurnListener {

    void onNotice(TurnNotice turnNotice);
}
