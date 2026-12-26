package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link Shape.Polygon} as a value: its area, its centroid, and its JSON, the plain list of vertices. */
class ShapePolygonTest {

    private static final String CELL = """
            {"resourceKind":"cell","kind":"rock","polygon":%s,"neighbours":[{},{},{}]}""";

    /** Its centroid isn't the mean of the four corners. */
    private static final List<Position> TRAPEZIUM = List.of(
            new Position(10, 20), new Position(16, 20), new Position(13, 23), new Position(10, 23));

    @Test
    void theAreaAndCentroidAreThoseOfTheEnclosedArea() {
        Shape.Polygon polygon = new Shape.Polygon(TRAPEZIUM);

        assertThat(polygon.area()).isCloseTo(13.5, within(1e-9));
        assertThat(polygon.centroid().distanceTo(new Position(10 + 7.0 / 3.0, 20 + 4.0 / 3.0))).isLessThan(1e-9);
    }

    @Test
    void changingTheListItWasMadeFromDoesNotChangeIt() {
        List<Position> vertices = new ArrayList<>(TRAPEZIUM);
        Shape.Polygon polygon = new Shape.Polygon(vertices);
        vertices.clear();

        assertThat(polygon.vertices()).isEqualTo(TRAPEZIUM);
    }

    @Test
    void aCellWritesItsPolygonAsAPlainListAndReadsItBack() {
        String triangle = "[{\"x\":0.0,\"y\":0.0},{\"x\":3.0,\"y\":0.0},{\"x\":0.0,\"y\":3.0}]";
        Cell cell = WorldJson.MODEL.fromJson(CELL.formatted(triangle), Cell.class);

        assertThat(WorldJson.MODEL.toTree(cell).get("polygon")).isEqualTo(WorldJson.MODEL.readTree(triangle));
        assertThat(cell.shape()).isEqualTo(new Shape.Polygon(cell.polygon()));
    }

    @Test
    void aBadPolygonInJsonIsAnErrorNamingTheKey() {
        String clockwise = "[{\"x\":0.0,\"y\":0.0},{\"x\":0.0,\"y\":3.0},{\"x\":3.0,\"y\":0.0}]";

        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(CELL.formatted(clockwise), Cell.class))
                .isInstanceOf(WorldJsonException.class).hasMessageContaining("polygon: must be counter-clockwise");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(CELL.formatted("null"), Cell.class))
                .isInstanceOf(WorldJsonException.class).hasMessageContaining("polygon: required");
    }
}
