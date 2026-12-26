package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ResourceNotFoundException;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.MobMemories;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import java.util.Optional;
import org.springframework.transaction.support.TransactionTemplate;

/** The request of a claimed turn, read from the committed area in one {@code readOnly} transaction. */
class CommittedTurns {

    private final AreaRepository areaRepository;
    private final MobMemories mobMemories;
    private final IntelligenceProperties intelligenceProperties;
    private final TransactionTemplate readOnly;
    private final Spans spans;

    CommittedTurns(AreaRepository areaRepository, MobMemories mobMemories,
            IntelligenceProperties intelligenceProperties, TransactionTemplate readOnly, Spans spans) {
        this.areaRepository = areaRepository;
        this.mobMemories = mobMemories;
        this.intelligenceProperties = intelligenceProperties;
        this.readOnly = readOnly;
        this.spans = spans;
    }

    /** Empty when the area's turn isn't this one any more; a {@code world.intelligence.context} span. */
    Optional<TurnRequest> request(TurnOutbox.Due due) {
        Optional<TurnRequest> request = spans.in("world.intelligence.context",
                () -> readOnly.execute(_ -> read(due)));
        return request == null ? Optional.empty() : request;
    }

    private Optional<TurnRequest> read(TurnOutbox.Due due) {
        AreaSnapshot snapshot;
        try {
            snapshot = areaRepository.load(due.areaId());
        } catch (ResourceNotFoundException e) {
            return Optional.empty();
        }
        Turn up = snapshot.area().activeEntity();
        if (up == null || !up.entity().equals(due.entity()) || up.since() != due.since()) {
            return Optional.empty();
        }
        IntelligenceProperties.Service service = intelligenceProperties.services().get(due.principal());
        return new TurnContexts(service, mobMemories.load(due.areaId())).of(snapshot, due.entity(), due.since());
    }
}
