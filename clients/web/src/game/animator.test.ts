import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AreaAnimator } from './animator.ts';
import {
  ORBITER,
  RAT,
  at,
  entity,
  intent,
  positionIn,
  resetSeq,
  logEntry,
  stepEnd,
  waitEnd,
  world,
} from './animTestKit.ts';

const T0 = 1_000_000; // wall time, injected: the animator never reads a clock
const GOBLIN = 'entity:00000000-0000-4000-8000-000000000010';

beforeEach(() => resetSeq());

function started(time: number, id: string) {
  return logEntry('action-start', time, { resource: id });
}

/**
 * An advance of 50 game seconds: the orbiter starts stepping at game time 10 and arrives at 60, a
 * rat waits in between. It plays for the duration preference (500 ms by default), however long that is in game time.
 */
function longAdvance() {
  return [
    intent(10),
    started(10, ORBITER),
    waitEnd(35, RAT, 10, 10),
    stepEnd(60, ORBITER, at(4, 8), { reached: true }),
  ];
}

function before() {
  return world(entity(ORBITER, 0, 0), entity(RAT, 10, 10));
}
function after() {
  return world(entity(ORBITER, 4, 8), entity(RAT, 10, 10));
}

/** A function pushing an advance: an intent at game time `time`, then the orbiter's step to (4, y) over a second. */
function stepPusher(animator: AreaAnimator, truth: ReturnType<typeof world>) {
  return (time: number, y: number, wall: number) =>
    animator.push(stepAdvance(time, y), truth, wall);
}

function stepAdvance(time: number, y: number) {
  return [
    intent(time),
    started(time, ORBITER),
    stepEnd(time + 1, ORBITER, at(4, y), { reached: true }),
  ];
}

describe('AreaAnimator', () => {
  it('is idle at first: it shows the truth itself', () => {
    const animator = new AreaAnimator();
    const truth = before();
    expect(animator.busy).toBe(false);
    expect(animator.frame(truth, T0).resources).toBe(truth);
    animator.tick(T0 + 1000);
    expect(animator.busy).toBe(false);
  });

  it('plays an advance for 500 ms whatever its game time, the orbiter moving all along', () => {
    const animator = new AreaAnimator();
    const truth = after();
    animator.hold(before(), T0);
    animator.push(longAdvance(), truth, T0);
    function orbiterAt(ms: number) {
      animator.tick(T0 + ms);
      return positionIn(animator.frame(truth, T0 + ms).resources, ORBITER);
    }
    expect(animator.busy).toBe(true);
    expect(orbiterAt(0)).toEqual(at(0, 0));
    expect(orbiterAt(125)).toEqual(at(1, 2));
    expect(orbiterAt(250)).toEqual(at(2, 4));
    expect(orbiterAt(499)?.y).toBeCloseTo(7.984);
    expect(animator.busy).toBe(true);
    expect(orbiterAt(500)).toEqual(at(4, 8));
    expect(animator.busy).toBe(false);
    expect(animator.frame(truth, T0 + 500).resources).toBe(truth);
  });

  it('places actions by game time: 5 s at 500 ms, the player from 0 ms, a goblin from 200 ms, both arriving at 500 ms', () => {
    const animator = new AreaAnimator();
    const truth = world(entity(ORBITER, 5, 0), entity(GOBLIN, 10, 6));
    animator.push(
      [
        intent(100),
        started(100, ORBITER),
        started(102, GOBLIN),
        stepEnd(105, ORBITER, at(5, 0), { reached: true }),
        stepEnd(105, GOBLIN, at(10, 6), { reached: true }),
      ],
      world(entity(ORBITER, 0, 0), entity(GOBLIN, 10, 0)),
      T0,
    );
    function positions(ms: number) {
      const frame = animator.frame(truth, T0 + ms).resources;
      return [positionIn(frame, ORBITER), positionIn(frame, GOBLIN)];
    }
    expect(positions(0)).toEqual([at(0, 0), at(10, 0)]);
    expect(positions(100)).toEqual([at(1, 0), at(10, 0)]);
    expect(positions(200)).toEqual([at(2, 0), at(10, 0)]); // the goblin starts now
    expect(positions(350)[0]).toEqual(at(3.5, 0));
    expect(positions(350)[1]?.y).toBeCloseTo(3);
    animator.tick(T0 + 500);
    expect(animator.busy).toBe(false);
    expect(positions(500)).toEqual([at(5, 0), at(10, 6)]);
  });

  it('an advance with no game time passing plays its changes together over the whole 500 ms', () => {
    const animator = new AreaAnimator();
    animator.push(
      [
        intent(7),
        stepEnd(7, ORBITER, at(4, 0), { reached: true }),
        stepEnd(7, RAT, at(10, 6), { reached: true }),
      ],
      before(),
      T0,
    );
    const frame = animator.frame(before(), T0 + 250).resources;
    expect(positionIn(frame, ORBITER)).toEqual(at(2, 0));
    expect(positionIn(frame, RAT)).toEqual(at(10, 8));
  });

  it('plays for the duration it is given, read as each advance starts', () => {
    let duration = 1000;
    const animator = new AreaAnimator({ duration: () => duration });
    animator.push(longAdvance(), before(), T0);
    duration = 250; // too late for this one
    animator.tick(T0 + 999);
    expect(animator.busy).toBe(true);
    expect(positionIn(animator.frame(after(), T0 + 500).resources, ORBITER)).toEqual(at(2, 4));
    animator.tick(T0 + 1000);
    expect(animator.busy).toBe(false);
    animator.push(stepAdvance(70, 12), after(), T0 + 1000); // the next one takes 250 ms
    animator.tick(T0 + 1249);
    expect(animator.busy).toBe(true);
    animator.tick(T0 + 1250);
    expect(animator.busy).toBe(false);
  });

  it('holds the old state until the log entries arrive, then plays from it', () => {
    const animator = new AreaAnimator();
    const truth = after();
    animator.hold(before(), T0);
    // the store is already at the end state; the room still shows the old one
    expect(positionIn(animator.frame(truth, T0 + 100).resources, ORBITER)).toEqual(at(0, 0));
    animator.tick(T0 + 100);
    expect(animator.busy).toBe(true);
    animator.push(longAdvance(), truth, T0 + 200);
    expect(positionIn(animator.frame(truth, T0 + 200).resources, ORBITER)).toEqual(at(0, 0));
    expect(positionIn(animator.frame(truth, T0 + 325).resources, ORBITER)).toEqual(at(1, 2));
  });

  it('gives up holding when the log entries do not come: back to the truth', () => {
    const animator = new AreaAnimator({ holdMs: 1000 });
    const truth = after();
    animator.hold(before(), T0);
    animator.tick(T0 + 999);
    expect(animator.busy).toBe(true);
    animator.tick(T0 + 1000);
    expect(animator.busy).toBe(false);
    expect(animator.frame(truth, T0 + 1000).resources).toBe(truth);
  });

  it('entries that arrive first (no hold) play from the state shown when they arrive', () => {
    const animator = new AreaAnimator();
    animator.push(longAdvance(), before(), T0);
    expect(positionIn(animator.frame(after(), T0 + 250).resources, ORBITER)).toEqual(at(2, 4));
  });

  it('queues an advance that arrives mid-animation and plays it after the current one', () => {
    const animator = new AreaAnimator();
    const truth = world(entity(ORBITER, 4, 12), entity(RAT, 10, 10));
    animator.push(longAdvance(), before(), T0);
    animator.tick(T0 + 100);
    animator.push(stepAdvance(70, 12), truth, T0 + 100);
    expect(animator.queued).toBe(1);
    expect(animator.skipped).toBe(0);
    // the current advance is not cut short
    animator.tick(T0 + 400);
    expect(positionIn(animator.frame(truth, T0 + 400).resources, ORBITER)?.y).toBeCloseTo(8 * 0.8);
    animator.tick(T0 + 500);
    // the queued one plays from where the first ended: (4,8) -> (4,12)
    expect(positionIn(animator.frame(truth, T0 + 750).resources, ORBITER)).toEqual(at(4, 10));
    animator.tick(T0 + 1000);
    expect(animator.busy).toBe(false);
  });

  it('an advance with nothing to show ends the hold at once', () => {
    const animator = new AreaAnimator();
    animator.hold(before(), T0);
    animator.push([intent(10)], after(), T0 + 5);
    expect(animator.busy).toBe(false);
  });

  it('tells subscribers when it becomes busy and when it is idle again', () => {
    const animator = new AreaAnimator();
    const seen: boolean[] = [];
    animator.subscribe(() => seen.push(animator.busy));
    animator.hold(before(), T0);
    animator.push(longAdvance(), after(), T0 + 1);
    animator.tick(T0 + 501);
    expect(seen[0]).toBe(true);
    expect(seen[seen.length - 1]).toBe(false);
  });

  it('reset drops everything and shows the truth', () => {
    const animator = new AreaAnimator();
    const listener = vi.fn();
    animator.subscribe(listener);
    animator.push(longAdvance(), before(), T0);
    animator.reset();
    expect(animator.busy).toBe(false);
    expect(animator.queued).toBe(0);
    expect(animator.skipped).toBe(0);
    expect(animator.frame(after(), T0 + 10).actedUpon.size).toBe(0);
  });

  it('names the targets of an effect as acted upon from its moment on', () => {
    const animator = new AreaAnimator();
    const hit = logEntry('effect', 12, { resource: RAT, loggedEffect: { type: 'damage' } });
    animator.hold(before(), T0);
    animator.push([intent(10), started(10, ORBITER), hit, waitEnd(20, ORBITER, 0, 0)], after(), T0);
    expect(animator.frame(after(), T0 + 10).actedUpon.size).toBe(0);
    expect([...animator.frame(after(), T0 + 100).actedUpon]).toEqual([[RAT, 'damage']]);
    animator.tick(T0 + 600);
    expect(animator.frame(after(), T0 + 600).actedUpon.size).toBe(0); // the advance is over
  });
});

describe('AreaAnimator: the backlog', () => {
  it('by default every queued advance plays in turn, none snaps', () => {
    const animator = new AreaAnimator();
    const truth = world(entity(ORBITER, 4, 20), entity(RAT, 10, 10));
    animator.push(longAdvance(), before(), T0);
    const pushStep = stepPusher(animator, truth);
    pushStep(70, 12, T0 + 10);
    pushStep(80, 16, T0 + 20);
    pushStep(90, 20, T0 + 30);
    expect(animator.queued).toBe(3);
    animator.tick(T0 + 500); // the first advance is over; (4,8) -> (4,12) plays
    expect([animator.skipped, animator.queued]).toEqual([0, 2]);
    expect(positionIn(animator.frame(truth, T0 + 750).resources, ORBITER)).toEqual(at(4, 10));
    animator.tick(T0 + 1000); // (4,12) -> (4,16) plays
    expect(positionIn(animator.frame(truth, T0 + 1250).resources, ORBITER)).toEqual(at(4, 14));
    animator.tick(T0 + 2000);
    expect(animator.busy).toBe(false);
  });

  it('is behind while entries are waited for or an advance is queued, not while the last one plays', () => {
    const animator = new AreaAnimator();
    const told = vi.fn(() => animator.behind);
    animator.subscribe(told);
    animator.hold(before(), T0);
    expect(animator.behind).toBe(true);
    animator.push(longAdvance(), after(), T0);
    expect([animator.busy, animator.behind]).toEqual([true, false]);
    stepPusher(animator, after())(70, 12, T0 + 10);
    expect(animator.behind).toBe(true);
    animator.tick(T0 + 500); // the first is over, the second plays
    expect([animator.busy, animator.behind]).toEqual([true, false]);
    expect(told).toHaveLastReturnedWith(false);
  });

  it('duration 0 (off) snaps every advance to its end state at once, even a lone one', () => {
    const animator = new AreaAnimator({ duration: () => 0 });
    animator.push(longAdvance(), before(), T0);
    expect(animator.busy).toBe(false);
    expect(animator.skipped).toBe(1);
  });

  it('skipping is read as each advance starts, so switching it on mid-backlog snaps what waits', () => {
    let skip = false;
    const animator = new AreaAnimator({ skipBacklog: () => skip });
    const truth = world(entity(ORBITER, 4, 20), entity(RAT, 10, 10));
    animator.push(longAdvance(), before(), T0);
    const pushStep = stepPusher(animator, truth);
    pushStep(70, 12, T0 + 10);
    pushStep(80, 16, T0 + 20);
    pushStep(90, 20, T0 + 30);
    skip = true;
    animator.tick(T0 + 500);
    expect(animator.skipped).toBe(2);
    expect(positionIn(animator.frame(truth, T0 + 750).resources, ORBITER)).toEqual(at(4, 18));
  });

  it('skipping on: past one queued advance the older ones snap to their end state, not sped up', () => {
    const animator = new AreaAnimator({ skipBacklog: () => true });
    const truth = world(entity(ORBITER, 4, 20), entity(RAT, 10, 10));
    animator.push(longAdvance(), before(), T0);
    const pushStep = stepPusher(animator, truth);
    pushStep(70, 12, T0 + 10);
    pushStep(80, 16, T0 + 20);
    pushStep(90, 20, T0 + 30);
    // only the newest waits to play; the two before it will snap
    expect(animator.queued).toBe(1);
    animator.tick(T0 + 500); // the first advance is over
    // the snapped ones were applied at once and the newest plays: (4,16) -> (4,20)
    expect([animator.skipped, animator.queued]).toEqual([2, 0]);
    expect(positionIn(animator.frame(truth, T0 + 750).resources, ORBITER)).toEqual(at(4, 18));
    // that advance takes the normal 500 ms
    animator.tick(T0 + 999);
    expect(animator.busy).toBe(true);
    animator.tick(T0 + 1000);
    expect(animator.busy).toBe(false);
  });

  it('skipping on: two advances in one push, the older snaps when a third waits behind a playing one', () => {
    const animator = new AreaAnimator({ skipBacklog: () => true });
    const truth = world(entity(ORBITER, 4, 16), entity(RAT, 10, 10));
    animator.push(longAdvance(), before(), T0);
    animator.push([...stepAdvance(70, 12), ...stepAdvance(80, 16)], truth, T0 + 10);
    animator.tick(T0 + 500);
    expect(animator.skipped).toBe(1);
    expect(positionIn(animator.frame(truth, T0 + 750).resources, ORBITER)).toEqual(at(4, 14));
  });

  it('skipping on: an advance arriving with nothing waiting is not skipped', () => {
    const animator = new AreaAnimator({ skipBacklog: () => true });
    const truth = after();
    animator.push(longAdvance(), before(), T0);
    animator.tick(T0 + 500);
    animator.push(stepAdvance(70, 12), truth, T0 + 800);
    expect(animator.skipped).toBe(0);
    expect(animator.busy).toBe(true);
  });
});
