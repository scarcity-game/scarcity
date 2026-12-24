package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.combat.StrikeOdds;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.SeenAreas;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/world/odds/strike} (contract: docs/actions.md, "Odds"): what a strike would draw. A read of the
 * committed area: it takes no lock, draws nothing and writes nothing.
 */
@RestController
public class OddsController {

    private final ResourceStore resourceStore;
    private final AreaRepository areaRepository;
    private final SeenAreas seenAreas;
    private final TransactionTemplate readOnly;

    OddsController(ResourceStore resourceStore, AreaRepository areaRepository, SeenAreas seenAreas,
            PlatformTransactionManager transactionManager) {
        this.resourceStore = resourceStore;
        this.areaRepository = areaRepository;
        this.seenAreas = seenAreas;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
        this.readOnly.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    /** There is no such striker: a 404. */
    private static final class UnknownStriker extends RuntimeException {

        private static final long serialVersionUID = 1L;

        UnknownStriker(String striker) {
            super("unknown entity " + striker);
        }
    }

    @GetMapping(path = "/api/world/odds/strike", produces = MediaType.APPLICATION_JSON_VALUE)
    public StrikeOdds strike(@RequestParam String striker, @RequestParam String target) {
        return readOnly.execute(_ -> {
            String areaId = resourceStore.areaOf(striker).orElseThrow(() -> new UnknownStriker(striker));
            AreaView areaView = areaRepository.load(areaId).view();
            if (!areaView.exists(striker)) {
                throw new UnknownStriker(striker);
            }
            if (seenAreas.hides(areaId, target)) {
                throw new InvalidAction("target: " + target + " is out of sight");
            }
            return StrikeOdds.of(areaView, striker, target);
        });
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(UnknownStriker exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> invalid(InvalidAction exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> missing(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
