package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.rules.LogTag;

/** An entry with no version left to fill in when the advance ends: it goes to the log as it was made. */
abstract class SettledEntry extends LogEntry {

    SettledEntry(Head head, LogTag logTag) {
        super(head, logTag);
    }

    @Override
    final LogEntry withVersions(WrittenVersions writtenVersions) {
        return this;
    }
}
