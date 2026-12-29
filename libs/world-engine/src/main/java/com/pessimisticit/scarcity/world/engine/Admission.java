package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.engine.IntentRejected.Reason;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.BoundAction;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;

/** Whether an intent may start in an area (docs/actions.md, "Intents"), in the order of its status codes. */
final class Admission {

    private final AreaRun areaRun;
    private final Catalogue catalogue;

    Admission(AreaRun areaRun, Catalogue catalogue) {
        this.areaRun = areaRun;
        this.catalogue = catalogue;
    }

    /**
     * @param activeEntity the active entity (docs/actions.md, "Turns"); only it may act
     * @throws IntentRejected with the first rule that fails
     */
    BoundAction<?> check(Intent intent, String activeEntity) {
        Entity state = turnOf(intent.entity(), intent.ifVersion(), activeEntity);
        try {
            return catalogue.start(intent.actionSpec(), new Actor(intent.entity(), state, areaRun));
        } catch (InvalidAction e) {
            throw new IntentRejected(Reason.INVALID, e.getMessage());
        }
    }

    /**
     * The entity {@code id}, which may start something now, whatever that is.
     *
     * @param ifVersion the version the choice is made on; null: any
     * @throws IntentRejected with the first rule that fails
     */
    Entity turnOf(String id, Long ifVersion, String activeEntity) {
        if (!areaRun.exists(id)) {
            throw new IntentRejected(Reason.UNKNOWN_ENTITY, "entity: no entity " + id + " in " + areaRun.areaId());
        }
        Entity state = areaRun.peek(id);
        if (state.controller() == null) {
            throw new IntentRejected(Reason.NOT_CONTROLLED, "entity: " + id + " has no controller");
        }
        Long version = areaRun.version(id);
        if (ifVersion != null && !ifVersion.equals(version)) {
            throw new IntentRejected(Reason.STALE, "ifVersion: " + id + " is at version " + version
                    + ", not " + ifVersion);
        }
        if (!state.idle()) {
            throw new IntentRejected(Reason.BUSY, "entity: " + id + " already has an action ("
                    + state.actionInProgress().type() + " until " + state.actionInProgress().end() + ")");
        }
        checkTurn(id, activeEntity);
        return state;
    }

    /**
     * Only the active entity may act, and an area with no player, npc or arrival has none (docs/actions.md, "Turns").
     */
    private void checkTurn(String id, String activeEntity) {
        if (activeEntity == null) {
            throw new IntentRejected(Reason.NOT_ACTIVE, "entity: " + areaRun.areaId()
                    + " has no player, npc or arrival in it; its time stands still");
        }
        if (!id.equals(activeEntity)) {
            throw new IntentRejected(Reason.NOT_ACTIVE,
                    "entity: " + id + " is pending; " + activeEntity + " is the active entity");
        }
    }
}
