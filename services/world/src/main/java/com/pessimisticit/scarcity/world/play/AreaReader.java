package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaLogReader;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.SeenAreas;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Optional;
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
    private final AreaLogReader areaLogReader;
    private final TransactionTemplate readOnly;

    AreaReader(ResourceStore resourceStore, AreaRepository areaRepository, SeenAreas seenAreas,
            AreaLogReader areaLogReader, PlatformTransactionManager transactionManager) {
        this.resourceStore = resourceStore;
        this.areaRepository = areaRepository;
        this.seenAreas = seenAreas;
        this.areaLogReader = areaLogReader;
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
     * The area of {@code entity}, as last committed, for an answer about that entity. It is given to whoever is served
     * the entity itself: the one place that says so.
     *
     * @throws UnknownEntity if no area has it, or it is out of the player's sight, remembered or not
     *     (docs/resources.md, "What a player sees")
     */
    AreaView areaOf(String entity) {
        return readOnly.execute(_ -> load(entity));
    }

    /**
     * The area of {@code entity}, for an answer about {@code target} too.
     *
     * @throws UnknownEntity as {@link #areaOf(String)}
     * @throws InvalidAction if {@code target} is out of the player's sight
     */
    AreaView areaOf(String entity, String target) {
        return readOnly.execute(_ -> {
            AreaView areaView = load(entity);
            if (seenAreas.hides(areaView.areaId(), target)) {
                throw new InvalidAction("target: " + target + " is out of sight");
            }
            return areaView;
        });
    }

    /**
     * The area of {@code entity} as clients are shown it, what is remembered included, for an answer that must tell
     * no more than that.
     *
     * @throws UnknownEntity if no area has it, or it isn't in what is shown
     */
    AreaView shownWith(String entity) {
        return readOnly.execute(_ -> {
            AreaView shown = areaRepository.loadShown(resourceStore.areaOf(entity)
                    .orElseThrow(() -> new UnknownEntity(entity)));
            if (!shown.exists(entity)) {
                throw new UnknownEntity(entity);
            }
            return shown;
        });
    }

    /**
     * {@link #shownWith} for {@code caller} to act for {@code entity}.
     *
     * @throws IntentRejected if {@code caller} doesn't control it
     */
    AreaView shownTo(Controller caller, String entity) {
        AreaView shown = shownWith(entity);
        if (!caller.equals(shown.peek(entity).controller())) {
            throw new IntentRejected(IntentRejected.Reason.NOT_CONTROLLED, "the caller doesn't control " + entity);
        }
        return shown;
    }

    /**
     * {@link #shownWith} for an answer about what {@code entity} is now.
     *
     * @throws UnknownEntity also if it is only remembered
     */
    AreaView inSight(String entity) {
        AreaView shown = shownWith(entity);
        if (shown.peek(entity).remembered()) {
            throw new UnknownEntity(entity);
        }
        return shown;
    }

    /** An area and its game. */
    record Place(String game, String area) {
    }

    /**
     * Where {@code entity} is: the area clients are shown it in, else the one its departure from {@code from} took it
     * to, as they read it in the log, whether or not it has arrived.
     *
     * @param from the area it was in before; null: not known
     * @throws UnknownEntity if neither says
     */
    Place placeOf(String entity, String from) {
        return readOnly.execute(_ -> seenAreas.areaShowing(entity)
                .or(() -> from == null ? Optional.empty() : areaLogReader.departedTo(from, entity))
                .flatMap(area -> resourceStore.parentOf(area).map(game -> new Place(game, area)))
                .orElseThrow(() -> new UnknownEntity(entity)));
    }

    /** The area {@code areaId} as clients are shown it. */
    AreaView shown(String areaId) {
        return readOnly.execute(_ -> areaRepository.loadShown(areaId));
    }

    private AreaView load(String entity) {
        String areaId = resourceStore.areaOf(entity).orElseThrow(() -> new UnknownEntity(entity));
        if (seenAreas.hides(areaId, entity)) {
            throw new UnknownEntity(entity);
        }
        AreaView areaView = areaRepository.load(areaId).view();
        if (!areaView.exists(entity)) {
            throw new UnknownEntity(entity);
        }
        return areaView;
    }
}
