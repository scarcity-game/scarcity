import { beforeEach, describe, expect, it } from 'vitest';
import {
  Timeline,
  actedUponAt,
  advanceProgress,
  applyAdvance,
  lerpPoint,
  motionTarget,
  planAdvance,
  resourcesAt,
  splitAdvances,
} from './animation.ts';
import {
  AREA,
  ORBITER,
  PEBBLE,
  RAT,
  at,
  changed,
  entity,
  intent,
  logEntry,
  positionIn,
  resetSeq,
  stepEnd,
  stepEndWith,
  waitEnd,
  world,
} from './animTestKit.ts';

beforeEach(() => resetSeq());

const GOBLIN = 'entity:00000000-0000-4000-8000-000000000010';

/** The plan of one advance made of these entries. */
function planOf(before: ReturnType<typeof world>, ...entries: ReturnType<typeof logEntry>[]) {
  const [advance] = splitAdvances(entries);
  return planAdvance(before, advance!);
}

function started(time: number, id: string) {
  return logEntry('action-start', time, { resource: id });
}

describe('progress', () => {
  it('runs 0 to 1 through an advance on the wall time it is given', () => {
    const start = 1000;
    expect(advanceProgress(start, start, 500)).toBe(0);
    expect(advanceProgress(start, start + 125, 500)).toBeCloseTo(0.25);
    expect(advanceProgress(start, start + 500, 500)).toBe(1);
    expect(advanceProgress(start, start + 9999, 500)).toBe(1);
    expect(advanceProgress(start, start - 5, 500)).toBe(0);
  });

  it('is 1 for an advance with no length', () => {
    expect(advanceProgress(0, 0, 0)).toBe(1);
  });
});

describe('the timeline', () => {
  const timeline = new Timeline([intent(10), logEntry('effect', 12), logEntry('effect', 20)]);

  it('maps game time to (t - t0) / (t1 - t0)', () => {
    expect(timeline.start).toBe(10);
    expect(timeline.at(10)).toBe(0);
    expect(timeline.at(12)).toBeCloseTo(0.2);
    expect(timeline.at(15)).toBeCloseTo(0.5);
    expect(timeline.at(20)).toBe(1);
    expect(timeline.startAt(12)).toBeCloseTo(0.2);
  });

  it('keeps a time outside the advance on its ends', () => {
    expect(timeline.startAt(3)).toBe(0);
    expect(timeline.at(99)).toBe(1);
  });

  it('with no game time passing, a motion spans it all and an instant shows at its end', () => {
    const still = new Timeline([intent(7), logEntry('effect', 7)]);
    expect(still.startAt(7)).toBe(0);
    expect(still.at(7)).toBe(1);
  });
});

describe('advances', () => {
  it('start at an intent, drop snapshots, and are playable when an entry shows something', () => {
    const lead = logEntry('action-end', 9, { resource: RAT });
    const snap = logEntry('snapshot', 9);
    const i1 = intent(10);
    const s1 = logEntry('action-start', 10, { resource: ORBITER });
    const i2 = intent(12);
    const advances = splitAdvances([lead, snap, i1, s1, i2]);
    expect(advances.map((advance) => advance.entries)).toEqual([[lead], [i1, s1], [i2]]);
    expect(advances.map((advance) => advance.playable)).toEqual([true, true, false]);
    expect(splitAdvances([])).toEqual([]);
    expect(splitAdvances([snap])).toEqual([]);
  });

  it('are the entries that share an advance, however many mob turns were decided inside it', () => {
    function tag(entry: ReturnType<typeof logEntry>, advance: number) {
      return { ...entry, advance };
    }
    const playerIntent = tag(intent(10), 20);
    const playerStep = tag(logEntry('action-start', 10, { resource: ORBITER }), 20);
    const ratIntent = tag(intent(10.5, RAT), 20);
    const ratStep = tag(logEntry('action-start', 10.5, { resource: RAT }), 20);
    const goblinIntent = tag(intent(11, GOBLIN), 20);
    const next = tag(intent(12), 25);
    const advances = splitAdvances([
      playerIntent,
      playerStep,
      ratIntent,
      ratStep,
      goblinIntent,
      next,
    ]);
    expect(advances.map((advance) => advance.entries)).toEqual([
      [playerIntent, playerStep, ratIntent, ratStep, goblinIntent],
      [next],
    ]);
  });
});

describe('motions overlap on the timeline (#539)', () => {
  // A 5 s advance: the orbiter starts a step at 0 s, the goblin at 2 s, both arrive at 5 s.
  const before = world(entity(ORBITER, 0, 0), entity(GOBLIN, 10, 0));
  const plan = planOf(
    before,
    intent(0),
    started(0, ORBITER),
    started(2, GOBLIN),
    stepEnd(5, ORBITER, at(5, 0), { reached: true }),
    stepEnd(5, GOBLIN, at(10, 6), { reached: true }),
  );

  it("starts each mover at its action's start and ends both together", () => {
    expect(plan.motions.map((motion) => [motion.id, motion.start, motion.end])).toEqual([
      [ORBITER, 0, 1],
      [GOBLIN, 0.4, 1], // 2 s of 5 s: 200 ms of 500
    ]);
  });

  it('draws the orbiter moving from the start and the goblin only from 200 ms of 500', () => {
    function frameAt(ms: number) {
      return resourcesAt(plan, ms / 500);
    }
    expect(positionIn(frameAt(0), ORBITER)).toEqual(at(0, 0));
    expect(positionIn(frameAt(100), ORBITER)).toEqual(at(1, 0));
    expect(positionIn(frameAt(100), GOBLIN)).toEqual(at(10, 0));
    expect(positionIn(frameAt(200), GOBLIN)).toEqual(at(10, 0));
    expect(positionIn(frameAt(350), ORBITER)).toEqual(at(3.5, 0));
    expect(positionIn(frameAt(350), GOBLIN)?.y).toBeCloseTo(3);
    expect(positionIn(frameAt(500), ORBITER)).toEqual(at(5, 0));
    expect(positionIn(frameAt(500), GOBLIN)).toEqual(at(10, 6));
  });

  it('ends exactly at the state after the entries', () => {
    expect(resourcesAt(plan, 1)).toEqual(plan.after);
    const [advance] = splitAdvances([
      intent(0),
      stepEnd(5, ORBITER, at(5, 0), { reached: true }),
      stepEnd(5, GOBLIN, at(10, 6), { reached: true }),
    ]);
    expect(planAdvance(before, advance!).after).toEqual(applyAdvance(before, advance!));
  });

  it('moves an action begun in an earlier advance from the advance first game time', () => {
    // no action-start here: the step began before this advance
    const late = planOf(
      before,
      intent(10),
      stepEnd(15, ORBITER, at(5, 0), { reached: true }),
      waitEnd(20, GOBLIN, 10, 0),
    );
    expect(late.motions.map((motion) => [motion.id, motion.start, motion.end])).toEqual([
      [ORBITER, 0, 0.5],
    ]);
    expect(positionIn(resourcesAt(late, 0.25), ORBITER)).toEqual(at(2.5, 0));
    expect(positionIn(resourcesAt(late, 0.5), ORBITER)).toEqual(at(5, 0));
  });

  it('with no game time passing, plays every motion together over the whole advance', () => {
    const together = planOf(
      before,
      intent(7),
      stepEnd(7, ORBITER, at(4, 0), { reached: true }),
      stepEnd(7, GOBLIN, at(10, 8), { reached: true }),
    );
    const half = resourcesAt(together, 0.5);
    expect(positionIn(half, ORBITER)).toEqual(at(2, 0));
    expect(positionIn(half, GOBLIN)).toEqual(at(10, 4));
    expect(resourcesAt(together, 1)).toEqual(together.after);
  });

  it('moves part of the way at an action-progress, then the rest at its end', () => {
    const state = world(entity(ORBITER, 2, 2));
    const progress = logEntry('action-progress', 12, {
      resource: ORBITER,
      changes: [changed(ORBITER, 4, 2)],
    });
    const channel = planOf(
      state,
      intent(10),
      started(10, ORBITER),
      progress,
      stepEnd(14, ORBITER, at(6, 2), { reached: true }),
    );
    expect(
      channel.motions.map((motion) => [motion.from, motion.to, motion.start, motion.end]),
    ).toEqual([
      [at(2, 2), at(4, 2), 0, 0.5],
      [at(4, 2), at(6, 2), 0.5, 1],
    ]);
    expect(positionIn(resourcesAt(channel, 0.25), ORBITER)).toEqual(at(3, 2));
    expect(positionIn(resourcesAt(channel, 0.75), ORBITER)).toEqual(at(5, 2));
  });
});

describe('a step along its segment', () => {
  const before = world(entity(ORBITER, 2, 2));
  function run(...entries: ReturnType<typeof logEntry>[]) {
    return planOf(before, intent(10), started(10, ORBITER), ...entries);
  }

  it('goes to stoppedAt, not to params.to, when it was blocked', () => {
    const plan = run(
      stepEndWith({
        time: 11,
        id: ORBITER,
        to: at(9, 2),
        result: { reached: false, to: at(9, 2), stoppedAt: at(4, 2) },
        state: at(4, 2),
      }),
    );
    expect(plan.motions[0]).toMatchObject({ from: at(2, 2), to: at(4, 2) });
    expect(positionIn(resourcesAt(plan, 0.5), ORBITER)).toEqual(at(3, 2));
    expect(positionIn(resourcesAt(plan, 1), ORBITER)).toEqual(at(4, 2));
  });

  it("stops an interrupted step at the entry's position, never at params.to", () => {
    const plan = run(
      logEntry('action-interrupted', 11, {
        resource: ORBITER,
        actionInProgress: { type: 'step', params: { to: at(9, 2) }, start: 10, end: 11 },
        result: { reached: false, to: at(9, 2), stoppedAt: at(3.5, 2) },
        changes: [changed(ORBITER, 3.5, 2)],
      }),
    );
    expect(plan.motions[0]).toMatchObject({ from: at(2, 2), to: at(3.5, 2) });
    expect(positionIn(resourcesAt(plan, 1), ORBITER)).toEqual(at(3.5, 2));
  });

  it('takes stoppedAt for an interrupted step whose change has no position, and ignores contacts', () => {
    const interrupted = logEntry('action-interrupted', 11, {
      resource: ORBITER,
      actionInProgress: { type: 'step' },
      result: { stoppedAt: at(3, 2) },
      changes: [{ id: ORBITER, type: 'entity', op: 'changed' }],
    });
    expect(motionTarget(interrupted, interrupted.changes[0]!)).toEqual(at(3, 2));
    const contact = logEntry('contact', 11, {
      resource: ORBITER,
      result: { resources: [ORBITER, RAT] },
    });
    expect(splitAdvances([contact])[0]!.playable).toBe(false);
  });

  it('motionTarget: stoppedAt when blocked, params.to when reached, else the resulting state', () => {
    const change = changed(ORBITER, 4, 2);
    const blocked = stepEnd(11, ORBITER, at(9, 2), { reached: false, stoppedAt: at(4, 2) });
    const reached = stepEnd(11, ORBITER, at(9, 2), { reached: true, stoppedAt: at(9, 2) });
    expect(motionTarget(blocked, change)).toEqual(at(4, 2));
    expect(motionTarget(reached, change)).toEqual(at(9, 2));
    // a malformed stoppedAt falls back to params.to, a missing one to the state
    const odd = stepEnd(11, ORBITER, at(9, 2), { reached: false, stoppedAt: 'x' });
    expect(motionTarget(odd, change)).toEqual(at(9, 2));
    const bare = logEntry('action-end', 11, {
      resource: ORBITER,
      actionInProgress: { type: 'step' },
      changes: [change],
    });
    expect(motionTarget(bare, change)).toEqual(at(4, 2));
    // an entry that is not the end of the action moves the entity where its state says
    const effect = logEntry('effect', 11, { loggedEffect: { type: 'damage' } });
    expect(motionTarget(effect, change)).toEqual(at(4, 2));
    expect(motionTarget(effect, { id: ORBITER, type: 'entity', op: 'changed' })).toBeNull();
  });

  it('a step that goes nowhere makes no motion, and neither does a wait', () => {
    expect(run(stepEnd(11, ORBITER, at(2, 2), { reached: true })).motions).toEqual([]);
    const waiting = planOf(world(entity(RAT, 3, 3)), intent(10), waitEnd(11, RAT, 3, 3));
    expect(waiting.motions).toEqual([]);
    expect(positionIn(resourcesAt(waiting, 0.5), RAT)).toEqual(at(3, 3));
  });

  it('lerpPoint is linear', () => {
    expect(lerpPoint(at(0, 0), at(10, -4), 0.5)).toEqual(at(5, -2));
  });
});

describe('instants show at their moment', () => {
  const state = world(entity(PEBBLE, 2, 2));
  function destroy(time: number) {
    return logEntry('effect', time, {
      loggedEffect: { type: 'destroy' },
      changes: [{ id: PEBBLE, type: 'entity', op: 'destroyed' }],
    });
  }
  function create(time: number) {
    return logEntry('effect', time, {
      loggedEffect: { type: 'create' },
      changes: [
        {
          id: RAT,
          type: 'entity',
          op: 'created',
          parent: AREA,
          version: 1,
          state: { entityKind: 'fixed', position: at(5, 4) },
        },
      ],
    });
  }

  it('what is created appears at its game time and what is destroyed goes at its', () => {
    const plan = planOf(state, intent(0), create(2), destroy(8), waitEnd(10, PEBBLE, 2, 2));
    const early = resourcesAt(plan, 0.1);
    expect(early.has(RAT)).toBe(false);
    expect(early.has(PEBBLE)).toBe(true);
    const middle = resourcesAt(plan, 0.5);
    expect(middle.has(RAT)).toBe(true);
    expect(middle.has(PEBBLE)).toBe(true);
    const late = resourcesAt(plan, 0.9);
    expect(late.has(RAT)).toBe(true);
    expect(late.has(PEBBLE)).toBe(false);
    expect(resourcesAt(plan, 1).has(PEBBLE)).toBe(false);
  });

  it('marks what an effect acted upon from its moment, at least over the last quarter', () => {
    const interrupted = logEntry('effect', 4, {
      loggedEffect: { type: 'damage' },
      actedUpon: [
        { resource: ORBITER, interrupted: true },
        { resource: RAT, interrupted: false },
      ],
    });
    const plan = planOf(state, intent(0), interrupted, waitEnd(10, PEBBLE, 2, 2));
    expect(actedUponAt(plan, 0.3).size).toBe(0);
    expect([...actedUponAt(plan, 0.4).keys()].sort()).toEqual([ORBITER, RAT].sort());
    expect(actedUponAt(plan, 0.9).get(RAT)).toBe('damage');
    // an effect at the very end is marked over the last quarter
    const last = planOf(
      state,
      intent(0),
      logEntry('effect', 10, { resource: RAT, loggedEffect: { type: 'hit' } }),
    );
    expect(actedUponAt(last, 0.7).size).toBe(0);
    expect(actedUponAt(last, 0.75).get(RAT)).toBe('hit');
    // with no game time passing it is marked all along
    const together = planOf(
      state,
      intent(5),
      logEntry('effect', 5, { resource: RAT, loggedEffect: { type: 'hit' } }),
    );
    expect(actedUponAt(together, 0).get(RAT)).toBe('hit');
  });
});

describe('applyAdvance (the snap)', () => {
  it('applies every entry of an advance at once', () => {
    const state = world(entity(ORBITER, 0, 0), entity(RAT, 10, 10));
    const [advance] = splitAdvances([
      intent(10),
      stepEnd(11, ORBITER, at(4, 0), { reached: true }),
      stepEnd(12, ORBITER, at(4, 3), { reached: true }),
    ]);
    const end = applyAdvance(state, advance!);
    expect(positionIn(end, ORBITER)).toEqual(at(4, 3));
    expect(positionIn(end, RAT)).toEqual(at(10, 10));
    expect(positionIn(state, ORBITER)).toEqual(at(0, 0)); // the state it started from is untouched
  });
});
