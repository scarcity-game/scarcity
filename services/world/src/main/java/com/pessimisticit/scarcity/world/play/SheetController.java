package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.pessimisticit.scarcity.combat.CreatureSheet;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.Refit;
import com.pessimisticit.scarcity.world.model.rules.UnequipAction;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/world/sheet} (contract: docs/actions.md, "Sheet"): what an entity's numbers are and do, or would be
 * with an item on or off, for whoever is served the entity.
 */
@RestController
class SheetController {

    private final AreaReader areaReader;
    private final Catalogue catalogue;

    SheetController(AreaReader areaReader, Catalogue catalogue) {
        this.areaReader = areaReader;
        this.catalogue = catalogue;
    }

    /**
     * The 200 body: the sheet, and for a preview what would come off.
     *
     * @param unequipped the ids of the items that would come off; absent without {@code equip} or {@code unequip}
     */
    record Answer(@JsonUnwrapped CreatureSheet creatureSheet,
            @JsonInclude(JsonInclude.Include.NON_NULL) List<String> unequipped) {
    }

    @GetMapping(path = "/api/world/sheet", produces = MediaType.APPLICATION_JSON_VALUE)
    Answer sheet(@RequestParam String entity, @RequestParam(required = false) String equip,
            @RequestParam(required = false) String unequip) {
        if (equip != null && unequip != null) {
            throw new InvalidAction("equip, unequip: at most one of the two");
        }
        AreaView areaView = areaReader.areaOf(entity);
        if (equip == null && unequip == null) {
            return new Answer(CreatureSheet.of(areaView, entity, catalogue), null);
        }
        Refit.Refitted refitted = equip == null ? takenOff(areaView, entity, unequip)
                : putOn(areaView, entity, equip);
        return new Answer(CreatureSheet.of(refitted.areaView(), entity, catalogue), refitted.unequipped());
    }

    private Refit.Refitted putOn(AreaView areaView, String entity, String item) {
        return refit(areaView, entity, item, EquipAction.specFor(item)).equipped(item);
    }

    private Refit.Refitted takenOff(AreaView areaView, String entity, String item) {
        return refit(areaView, entity, item, UnequipAction.specFor(item)).unequipped(item);
    }

    /**
     * {@code entity}'s items to change, once {@code actionSpec} on {@code item} could start. An item it doesn't carry
     * is told apart from no other: the caller may not be served it.
     */
    private Refit refit(AreaView areaView, String entity, String item, ActionSpec actionSpec) {
        if (!areaView.itemsIn(entity).contains(item)) {
            throw new InvalidAction("item: it carries no item " + item);
        }
        catalogue.start(actionSpec, new Actor(entity, areaView.peek(entity), areaView));
        return new Refit(areaView, (Creature) areaView.peek(entity));
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(AreaReader.UnknownEntity exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> invalid(InvalidAction exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> missing(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
