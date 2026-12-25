package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.SeenAreas;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Reads the committed area an entity is in, for an answer the rules work out: no lock, no draw, no write. */
@Component
class AreaReader {

    private final ResourceStore resourceStore;
    private final AreaRepository areaRepository;
    private final SeenAreas seenAreas;
    private final TransactionTemplate readOnly;

    AreaReader(ResourceStore resourceStore, AreaRepository areaRepository, SeenAreas seenAreas,
            PlatformTransactionManager transactionManager) {
        this.resourceStore = resourceStore;
        this.areaRepository = areaRepository;
        this.seenAreas = seenAreas;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
        this.readOnly.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    /** There is no such entity: a 404. */
    static final class UnknownEntity extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private UnknownEntity(String entity) {
            super("unknown entity " + entity);
        }
    }

    /**
     * The area of {@code entity}, which is in it, as last committed.
     *
     * @throws UnknownEntity if no area has it
     */
    AreaView areaOf(String entity) {
        return readOnly.execute(_ -> load(areaIdOf(entity), entity));
    }

    /**
     * The area of {@code entity}, for an answer about {@code target} too.
     *
     * @throws UnknownEntity if no area has {@code entity}
     * @throws InvalidAction if {@code target} is out of the player's sight (docs/resources.md, "What a player sees")
     */
    AreaView areaOf(String entity, String target) {
        return readOnly.execute(_ -> {
            String areaId = areaIdOf(entity);
            AreaView areaView = load(areaId, entity);
            if (seenAreas.hides(areaId, target)) {
                throw new InvalidAction("target: " + target + " is out of sight");
            }
            return areaView;
        });
    }

    private String areaIdOf(String entity) {
        return resourceStore.areaOf(entity).orElseThrow(() -> new UnknownEntity(entity));
    }

    private AreaView load(String areaId, String entity) {
        AreaView areaView = areaRepository.load(areaId).view();
        if (!areaView.exists(entity)) {
            throw new UnknownEntity(entity);
        }
        return areaView;
    }
}
