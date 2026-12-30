package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.brawler.BrawlerProperties.ContemplateSettings;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.Collection;
import java.util.List;

/**
 * {@code wait}, feasible when there is nobody to fight in range or to follow ({@link Trail}) and nowhere to roam to
 * ({@link Roaming}), or nothing to do about the quarry ({@link Fight}), as with no way to it: something is in the way,
 * and waiting gives it its turn to move. With something to do in a fight, or somewhere to roam to, it contemplates now
 * and then: a pause, worth as much as makes it the given share of such turns.
 */
public final class WaitChoice implements Choice {

    private final Fight fight;
    private final Trail trail;
    private final Roaming roaming;
    private final Wait.Params params;
    private final ContemplateSettings contemplateSettings;

    WaitChoice(Fight fight, Trail trail, Roaming roaming, double duration,
            ContemplateSettings contemplateSettings) {
        this.fight = fight;
        this.trail = trail;
        this.roaming = roaming;
        this.params = new Wait.Params(duration);
        this.contemplateSettings = contemplateSettings;
    }

    @Override
    public String name() {
        return Wait.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        if (fight.on(situation)) {
            Collection<Plan> plans = fight.plans(situation).values();
            return plans.isEmpty() ? Plan.of(Wait.INSTANCE.spec(params)) : contemplate(plans);
        }
        if (trail.plan(situation).feasible()) {
            return Plan.none("there is somebody to follow");
        }
        Plan roam = roaming.plan(situation);
        return roam.feasible() ? contemplate(List.of(roam)) : Plan.of(Wait.INSTANCE.spec(params));
    }

    /** A pause instead of {@code others}, drawn for its share of the turns if all weights are equal. */
    private Plan contemplate(Collection<Plan> others) {
        double share = contemplateSettings.share();
        if (share == 0.0) {
            return Plan.none("there is something to do");
        }
        double worth = others.stream().mapToDouble(Plan::worth).sum();
        return Plan.of(Wait.INSTANCE.spec(new Wait.Params(contemplateSettings.duration())))
                .withWorth(worth * share / (1.0 - share));
    }
}
