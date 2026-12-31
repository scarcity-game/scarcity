package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * Every {@link Behaviour} there is, by what a mob does then: an {@link Intelligence} picks from these. Each one's
 * numbers are under its name in {@code behaviours} ({@link BehaviourSettings}); making one whose numbers aren't set
 * fails at startup.
 */
public final class Behaviours {

    private final BehaviourSettings settings;
    private final CommonProperties commonProperties;
    private final RandomGenerator rng;
    private final Paths paths;
    private final Quarry quarry;

    public Behaviours(BehaviourSettings settings, CommonProperties commonProperties, RandomGenerator rng,
            ObservationRegistry observations) {
        this.settings = settings;
        this.commonProperties = commonProperties;
        this.rng = rng;
        this.paths = new Paths(observations, commonProperties.principal(), settings.stepSettings().maxDistance());
        this.quarry = new Quarry(paths);
    }

    /** The first of {@code behaviours} that takes the turn. */
    public Behaviour first(Behaviour... behaviours) {
        return new InOrder(List.of(behaviours));
    }

    /** Any of {@code behaviours}, drawn by {@code controller.weights}. */
    public Behaviour either(Behaviour... behaviours) {
        return new Either(List.of(behaviours));
    }

    /** The first of {@code behaviours} that takes the turn, but now and then a pause instead. */
    public Behaviour contemplate(Behaviour... behaviours) {
        BehaviourSettings.ContemplateSettings pause = set("contemplate", settings.contemplateSettings());
        return new Contemplation(first(behaviours), pause.share(), pause.duration());
    }

    /** The first of {@code behaviours} that takes the turn, but only while somebody provokes it ({@link #confront}). */
    public Behaviour whenConfronted(Behaviour... behaviours) {
        return new Only(turn -> turn.mind().provoked() != null, first(behaviours));
    }

    /** The first of {@code behaviours} that takes the turn, for a species that is timid. */
    public Behaviour ifTimid(Behaviour... behaviours) {
        return new Only(turn -> turn.entity() instanceof Species species && species.timid(), first(behaviours));
    }

    /** Goes for a prize in sight and picks it up. */
    public Behaviour takePrize() {
        return new Grab(paths);
    }

    /** Falls asleep when nothing has stirred it for long. */
    public Behaviour sleep() {
        return new Slumber(set("sleep", settings.sleepSettings()).quiet(), commonProperties.allows(Sleep.NAME));
    }

    /** Yells at a new foe, once. */
    public Behaviour yell() {
        return new Alarm(quarry, set("yell", settings.yellSettings()).quiet(), commonProperties.allows(Yell.NAME));
    }

    /** Never takes a turn: it decides whether the mob is hurt enough to {@link #flee}. Put it before that. */
    public Behaviour loseNerve() {
        return new Nerve(set("flee", settings.fleeSettings()).until(), rng);
    }

    /**
     * Once it has lost its nerve, gets out of its foes' sight and rests; cornered, it strikes. With none in sight it
     * first runs from an unseen attack.
     */
    public Behaviour flee() {
        return first(new Retreat(quarry, new Heading(paths, true), underFire(), pausing()),
                new Flee(new Flight(paths), new Blow(quarry), pausing()));
    }

    /** Never takes a turn: it decides whether somebody provokes the mob. Put it before what goes by that. */
    public Behaviour confront() {
        return new Confrontation(quarry, set("confront", settings.confrontSettings()).patience());
    }

    /** Hurt by a foe it can't get at, waits out of its sight, and comes back to look. */
    public Behaviour withdraw() {
        return new Withdrawal(fighting(), new Trail(quarry, paths), new Flight(paths),
                set("withdraw", settings.withdrawSettings()).patience(), pausing());
    }

    /** Weighs all it can do about its foe: strike, throw, step nearer, equip, drink. */
    public Behaviour fight() {
        return fighting();
    }

    /** Holds back near its foe for the rest of its pack. */
    public Behaviour gather() {
        return new Pack(quarry, set("gather", settings.gatherSettings()), pausing());
    }

    /** Strikes its foe in reach. */
    public Behaviour strike() {
        return new Blow(quarry);
    }

    /** Steps toward its foe. */
    public Behaviour chase() {
        return new Chase(quarry);
    }

    /** With no foe in sight, goes after one by the stairs it left by. */
    public Behaviour follow() {
        return new Trail(quarry, paths);
    }

    /** With no foe in sight, goes to where it last saw one. */
    public Behaviour search() {
        return new Search(quarry, paths, set("search", settings.searchSettings()).maxAge());
    }

    /** With no foe in sight, goes the way an unseen attack came from, if it came since it last saw one. */
    public Behaviour trackNewAttack() {
        return new Tracking(quarry, new Heading(paths, true), underFire(), pausing(), true);
    }

    /** The same however long ago it last saw a foe: after {@link #search}, before {@link #listen}. */
    public Behaviour trackAttack() {
        return new Tracking(quarry, new Heading(paths, true), underFire(), pausing(), false);
    }

    /** With no foe in sight, goes toward a noise. */
    public Behaviour listen() {
        return new Listening(quarry, new Heading(paths, false), set("listen", settings.listenSettings()).maxAge());
    }

    /** With no foe in sight, goes anywhere there is a way to. */
    public Behaviour roam() {
        return new Roaming(quarry, paths, rng);
    }

    /** One whose species drifts goes roughly toward a foe it senses, straight at walls. */
    public Behaviour drift() {
        return new Drift(quarry, paths, set("drift", settings.driftSettings()).sd(), rng);
    }

    /** Takes a clear step anywhere, whoever is near. */
    public Behaviour wander() {
        return new Wander(paths, rng);
    }

    /** Takes a short step anywhere but toward a foe, or more often stands a while. */
    public Behaviour graze() {
        BehaviourSettings.GrazeSettings graze = set("graze", settings.grazeSettings());
        return new Contemplation(new Graze(paths, graze.distance(), rng), graze.share(), graze.duration());
    }

    /** Waits a moment, always: last, it is what a mob does with nothing to do. */
    public Behaviour pause() {
        return pausing();
    }

    private UnderFire underFire() {
        return new UnderFire(set("attacked", settings.attackedSettings()).maxAge());
    }

    private Fight fighting() {
        return new Fight(quarry, commonProperties);
    }

    private Pause pausing() {
        return new Pause(set("pause", settings.pauseSettings()).duration());
    }

    private static <T> T set(String name, T settings) {
        return Objects.requireNonNull(settings, "behaviours." + name + " isn't set");
    }
}
