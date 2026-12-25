package com.pessimisticit.scarcity.world.engine;

import java.util.List;

/** The version an advance writes each resource at. */
@FunctionalInterface
interface WrittenVersions {

    Long writtenVersion(String id);

    /** {@code changes} with every change that has no version yet given its resource's. */
    default List<LogChange> resolve(List<LogChange> changes) {
        return changes.stream()
                .map(change -> change.version() == null && change.op() != LogChange.Op.DESTROYED
                        ? change.withVersion(writtenVersion(change.id()))
                        : change)
                .toList();
    }
}
