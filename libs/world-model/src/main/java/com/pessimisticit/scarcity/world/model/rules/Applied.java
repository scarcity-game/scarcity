package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.Objects;
import tools.jackson.databind.node.ObjectNode;

/**
 * What {@link Action#apply} did: the entity's new state and the log entry's
 * {@code result} (null: none).
 */
public record Applied(Entity entity, Record result) {

    public Applied {
        Objects.requireNonNull(entity, "state");
    }

    public static Applied of(Entity entity) {
        return new Applied(entity, null);
    }

    /** The result as a log entry carries it, or null when there is none. */
    public ObjectNode resultJson() {
        return result == null ? null : WorldJson.MODEL.toObject(result);
    }

    /** {@link #resultJson} with the keys of {@code more} (null: none) added. */
    public ObjectNode resultWith(Record more) {
        ObjectNode json = resultJson();
        if (more == null) {
            return json;
        }
        ObjectNode added = WorldJson.MODEL.toObject(more);
        if (json != null) {
            json.setAll(added);
        }
        return json == null ? added : json;
    }
}
