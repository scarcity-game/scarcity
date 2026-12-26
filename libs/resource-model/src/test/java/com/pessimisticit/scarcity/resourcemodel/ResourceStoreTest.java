package com.pessimisticit.scarcity.resourcemodel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ResourceStoreTest extends AbstractDbTest {

    @Test
    void listScopedToAGame() {
        String g1 = create(resource(ResourceKind.GAME, 1), null);
        String g2 = create(resource(ResourceKind.GAME, 2), null);
        String a1 = create(resource(ResourceKind.AREA, 1), g1);
        String a2 = create(resource(ResourceKind.AREA, 2), g1);
        String b1 = create(resource(ResourceKind.AREA, 3), g2);
        String e1 = create(resource(ResourceKind.ENTITY, 1), a1);
        String e2 = create(resource(ResourceKind.ENTITY, 2), a2);
        String e3 = create(resource(ResourceKind.ENTITY, 3), b1);
        assertThat(store.find(ResourceKind.ENTITY, g1, Map.of(), 0, 50).items()).extracting(Resource::id)
                .containsExactly(e1, e2);
        assertThat(store.find(ResourceKind.ENTITY, g2, Map.of(), 0, 50).items()).extracting(Resource::id)
                .containsExactly(e3);
        assertThat(store.find(ResourceKind.AREA, g1, Map.of(), 0, 50).items()).extracting(Resource::id)
                .containsExactly(a1, a2);
        assertThat(store.find(ResourceKind.GAME, g2, Map.of(), 0, 50).items()).extracting(Resource::id)
                .containsExactly(g2);
        // paging counts only the game's resources
        Page<Resource> second = store.find(ResourceKind.ENTITY, g1, Map.of(), 1, 1);
        assertThat(second.total()).isEqualTo(2);
        assertThat(second.items()).extracting(Resource::id).containsExactly(e2);
        // the game is optional and an unknown game is empty
        assertThat(store.find(ResourceKind.ENTITY, null, Map.of(), 0, 200).total()).isGreaterThanOrEqualTo(3);
        assertThat(store.find(ResourceKind.ENTITY, ResourceKind.GAME.newId(), Map.of(), 0, 50).total()).isZero();
        assertThatThrownBy(() -> store.find(ResourceKind.ENTITY, a1, Map.of(), 0, 50))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.find(ResourceKind.ENTITY, "nope", Map.of(), 0, 50))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void versionRuleAndChildren() {
        String game = create(resource(ResourceKind.GAME, unique()), null);
        assertThat(store.get(game).orElseThrow().version()).isEqualTo(1);

        String area = create(resource(ResourceKind.AREA, 10.5), game);
        assertThat(store.get(game).orElseThrow().version()).isEqualTo(2);
        assertThat(store.get(game).orElseThrow().children()).containsExactly(area);
        assertThat(store.get(area).orElseThrow().version()).isEqualTo(1);

        String ent = create(resource(ResourceKind.ENTITY, "mobile"), area);
        assertThat(store.get(area).orElseThrow().version()).isEqualTo(2);
        assertThat(store.get(area).orElseThrow().children()).containsExactly(ent);
        assertThat(store.get(game).orElseThrow().version()).isEqualTo(2);

        WriteResult writeResult = tx.execute(_ -> store.update(resource(ResourceKind.ofId(ent), 1.25).withId(ent)));
        assertThat(writeResult.version()).isEqualTo(2);
        assertThat(writeResult.parentVersion()).isNull();
        assertThat(tx.execute(_ -> store.update(resource(ResourceKind.ofId(ent), 2.5).withId(ent))).version())
                .isEqualTo(3);
        assertThat(value(store.get(ent).orElseThrow())).isEqualTo(2.5);
        assertThat(store.get(area).orElseThrow().version()).isEqualTo(2);

        WriteResult deleteResult = tx.execute(_ -> store.delete(ent));
        assertThat(deleteResult.parentVersion()).isEqualTo(3);
        assertThat(store.get(area).orElseThrow().version()).isEqualTo(3);
        assertThat(store.get(area).orElseThrow().children()).isEmpty();
        assertThat(store.get(ent)).isEmpty();
    }

    @Test
    void areaIdIsDerivedFromParent() {
        String game = create(resource(ResourceKind.GAME, 1), null);
        String area = create(resource(ResourceKind.AREA, 1), game);
        String ent = create(resource(ResourceKind.ENTITY, 1), area);
        assertThat(store.areaOf(game)).isEmpty();
        assertThat(store.areaOf(area)).contains(area);
        assertThat(store.areaOf(ent)).contains(area);
        assertThat(store.parentOf(game)).isEmpty();
        assertThat(store.parentOf(area)).contains(game);
        assertThat(store.parentOf(ent)).contains(area);
        WriteResult writeResult = tx.execute(_ -> store.update(resource(ResourceKind.ENTITY, 2).withId(ent)));
        assertThat(writeResult.areaId()).isEqualTo(area);
        assertThat(writeResult.parentId()).isEqualTo(area);
    }

    @Test
    void rolledBackTransactionLeavesVersionAndStateUntouched() {
        String game = create(resource(ResourceKind.GAME, 1), null);
        String area = create(resource(ResourceKind.AREA, "before"), game);
        String ent = create(resource(ResourceKind.ENTITY, "before"), area);
        long areaV = store.get(area).orElseThrow().version();

        tx.executeWithoutResult(status -> {
            store.update(resource(ResourceKind.ofId(ent), "after").withId(ent));
            store.create(resource(ResourceKind.ENTITY, 1), area);
            store.delete(ent);
            status.setRollbackOnly();
        });

        assertThat(store.get(ent).orElseThrow().version()).isEqualTo(1);
        assertThat(value(store.get(ent).orElseThrow())).isEqualTo("before");
        assertThat(store.get(area).orElseThrow().version()).isEqualTo(areaV);
        assertThat(store.get(area).orElseThrow().children()).containsExactly(ent);
    }

    @Test
    void errors() {
        assertThatThrownBy(() -> tx.executeWithoutResult(
                _ -> store.update(resource(ResourceKind.ofId(ResourceKind.ENTITY.newId()), 1)
                        .withId(ResourceKind.ENTITY.newId()))))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> tx.executeWithoutResult(
                _ -> store.create(resource(ResourceKind.ENTITY, 1),
                        ResourceKind.AREA.newId())))
                .isInstanceOf(ResourceNotFoundException.class);
        String game = create(resource(ResourceKind.GAME, 1), null);
        String area = create(resource(ResourceKind.AREA, 1), game);
        assertThatThrownBy(() -> tx.executeWithoutResult(_ -> store.delete(game)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(area).isNotNull();
        assertThatThrownBy(() -> tx.executeWithoutResult(_ -> store.create(
                resource(ResourceKind.ENTITY, 1).withId(ResourceKind.AREA.newId()), null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listFilterAndPaging() {
        String tag = unique();
        for (int i = 0; i < 5; i++) {
            create(tagged(tag, i), null);
        }
        create(tagged("other-" + tag, 0), null);
        Page<Resource> p0 = store.find(ResourceKind.ENTITY, Map.of("name", tag), 0, 2);
        Page<Resource> p2 = store.find(ResourceKind.ENTITY, Map.of("name", tag), 2, 2);
        assertThat(p0.total()).isEqualTo(5);
        assertThat(p0.items()).hasSize(2);
        assertThat(p2.items()).hasSize(1);
        assertThat(value(p0.items().get(0))).isEqualTo(0.0);
        assertThat(value(p2.items().get(0))).isEqualTo(4.0);
        assertThat(store.find(ResourceKind.ENTITY, Map.of("name", tag, "hp", "3.0"), 0, 10).total()).isEqualTo(1);
        assertThat(store.find(ResourceKind.AREA, Map.of("name", tag), 0, 10).total()).isZero();
    }

    @Test
    void filterKeysAreValidatedAndNeverInjected() {
        assertThatThrownBy(() -> store.find(ResourceKind.GAME, Map.of("a'; DROP TABLE resources;--", "x"), 0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        // value is a bound parameter: a hostile value just matches nothing
        assertThat(store.find(ResourceKind.GAME, Map.of("tag", "x' OR '1'='1"), 0, 10).total()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resources", Long.class)).isNotNull();
    }

    @Test
    void childrenFilteredByType() {
        String game = create(resource(ResourceKind.GAME, 1), null);
        String a1 = create(resource(ResourceKind.AREA, 1), game);
        String a2 = create(resource(ResourceKind.AREA, 2), game);
        Page<Resource> all = store.children(game, null, 0, 10);
        assertThat(all.items()).extracting(Resource::id).containsExactly(a1, a2);
        assertThat(store.children(game, ResourceKind.ENTITY, 0, 10).total()).isZero();
    }

    @Test
    void listingsCountTheChildrenOfGamesAndAreasAndListTheOthers() {
        String game = create(resource(ResourceKind.GAME, 1), null);
        String area = create(resource(ResourceKind.AREA, 1), game);
        String empty = create(resource(ResourceKind.AREA, 2), game);
        String ent = create(resource(ResourceKind.ENTITY, 1), area);
        create(resource(ResourceKind.ENTITY, 2), area);
        String item = create(resource(ResourceKind.ITEM, 1), ent);

        Resource listedGame = store.find(ResourceKind.GAME, game, Map.of(), 0, 1).items().getFirst();
        assertThat(listedGame.children()).isNull();
        assertThat(listedGame.childCounts()).containsExactly(Map.entry("area", 2));
        assertThat(store.children(game, ResourceKind.AREA, 0, 10).items())
                .extracting(Resource::childCounts).containsExactly(Map.of("entity", 2), Map.of());
        Resource listedEntity = store.children(area, ResourceKind.ENTITY, 0, 10).items().getFirst();
        assertThat(listedEntity.children()).containsExactly(item);
        assertThat(listedEntity.childCounts()).isNull();
        // a GET by id still lists them
        assertThat(store.get(area).orElseThrow().children()).hasSize(2);
        assertThat(store.get(area).orElseThrow().childCounts()).isNull();
        assertThat(store.get(empty).orElseThrow().children()).isEmpty();
    }

    @Test
    void listTheResourceHoldingAChild() {
        String game = create(resource(ResourceKind.GAME, 1), null);
        create(resource(ResourceKind.AREA, 1), game);
        String a2 = create(resource(ResourceKind.AREA, 2), game);
        String ent = create(resource(ResourceKind.ENTITY, 1), a2);
        assertThat(store.find(new ResourceQuery(ResourceKind.AREA, game, ent, Map.of(), List.of()), 0, 50).items())
                .extracting(Resource::id).containsExactly(a2);
        assertThat(store.find(new ResourceQuery(ResourceKind.GAME, null, ent, Map.of(), List.of()), 0, 50).total())
                .isZero();
        assertThat(store.find(
                new ResourceQuery(ResourceKind.AREA, null, ResourceKind.ENTITY.newId(), Map.of(), List.of()),
                0, 50).total()).isZero();
        assertThatThrownBy(() ->
                store.find(new ResourceQuery(ResourceKind.AREA, null, "nope", Map.of(), List.of()), 0, 50))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
