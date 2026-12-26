package com.pessimisticit.scarcity.resourcemodel;

import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.Map;

/**
 * What {@link ResourceStore#find} looks for: resources of {@code resourceKind} whose state has
 * {@code state->>key = value} for every {@code filter} entry and each key in {@code has} as a top-level key with a
 * non-null value (presence filter).
 *
 * @param gameId limits to resources inside that game (null: all games): the game itself, its areas, their entities
 * @param childId limits to the resource holding it among its children (null: any), so at most one
 */
public record ResourceQuery(ResourceKind resourceKind, String gameId, String childId, Map<String, String> filter,
        List<String> has) {
}
