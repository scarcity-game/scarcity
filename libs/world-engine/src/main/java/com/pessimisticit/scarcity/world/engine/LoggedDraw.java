package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.Objects;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/** A draw in an effect entry's {@code draws}: the draw and what it was for ({@code "hit"}, {@code "damage"}). */
public record LoggedDraw(String forWhat, Draw draw) {

    public LoggedDraw {
        Objects.requireNonNull(forWhat, "forWhat");
        Objects.requireNonNull(draw, "draw");
    }

    /** {@code {"for": …, "dist": …, …}}. */
    public ObjectNode toJson() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("for", forWhat);
        node.setAll(WorldJson.MODEL.toObject(draw));
        return node;
    }
}
