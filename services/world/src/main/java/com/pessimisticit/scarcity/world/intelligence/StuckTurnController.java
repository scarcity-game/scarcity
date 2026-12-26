package com.pessimisticit.scarcity.world.intelligence;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.SeenAreas;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import org.springframework.http.MediaType;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/world/games/{id}/stuck-turn} (contract: docs/actions.md, "Intelligence services"): whether a bug in
 * an intelligence service holds a game's player up. The bug itself is in world's log and traces, never here.
 */
@RestController
public class StuckTurnController {

    private final TurnOutbox turnOutbox;
    private final AreaRepository areaRepository;
    private final SeenAreas seenAreas;
    private final IntelligenceProperties intelligenceProperties;
    private final TransactionTemplate readOnly;

    StuckTurnController(TurnOutbox turnOutbox, AreaRepository areaRepository, SeenAreas seenAreas,
            IntelligenceProperties intelligenceProperties, PlatformTransactionManager transactionManager) {
        this.turnOutbox = turnOutbox;
        this.areaRepository = areaRepository;
        this.seenAreas = seenAreas;
        this.intelligenceProperties = intelligenceProperties;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
        this.readOnly.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    /**
     * {@code entity} is whose turn it is; null when nobody's turn is stuck, or the player's character doesn't see it.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Answer(boolean stuck, String entity) {
    }

    @GetMapping(path = "/api/world/games/{gameId}/stuck-turn", produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer stuckTurn(@PathVariable String gameId) {
        return readOnly.execute(_ -> turnOutbox.stuck(gameId, intelligenceProperties.stuckAfter()).stream()
                .filter(this::holdsThePlayerUp).findFirst().map(this::shown).orElse(new Answer(false, null)));
    }

    /** The player waits only for the area its character is in or on its way to, not for one it has left. */
    private boolean holdsThePlayerUp(TurnOutbox.Stuck stuck) {
        return areaRepository.load(stuck.areaId()).holdsCharacter();
    }

    private Answer shown(TurnOutbox.Stuck stuck) {
        return new Answer(true, seenAreas.hides(stuck.areaId(), stuck.entity()) ? null : stuck.entity());
    }
}
