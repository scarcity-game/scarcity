import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Point } from '../components/shapes.ts';
import { deferred } from '../test/mockApi.ts';
import {
  goTo,
  GOBLIN,
  ME,
  mobAt,
  navigateButton,
  openMap,
  PEBBLE,
  pixel,
  stubSocket,
  THROW_RANGE,
  walkWorld,
  WALL,
  type StepOutcome,
} from '../test/walkWorld.ts';

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

/** Long enough for a step that shouldn't come. */
async function aWhile() {
  await act(() => new Promise((resolve) => setTimeout(resolve, 80)));
}

/** A walk east whose second step is held back until `release`. */
async function walkHeld(me: Record<string, unknown> = {}) {
  const held = deferred<StepOutcome>();
  const world = walkWorld({ me, onStep: (index) => (index === 1 ? held.promise : {}) });
  const map = await openMap();
  goTo(map.svg, 8, 0);
  await waitFor(() => expect(world.steps).toHaveLength(2));
  return { ...map, world, release: (outcome: StepOutcome = {}) => held.resolve(outcome) };
}

async function expectNoThirdStep(world: ReturnType<typeof walkWorld>) {
  await aWhile();
  expect(world.steps).toHaveLength(2);
}

describe('Navigate: the walk', () => {
  it('goes there in steps of at most 1 s, one post a turn, planned again after each', async () => {
    const world = walkWorld();
    const { svg } = await openMap();
    goTo(svg, 2.5, 0);
    await waitFor(() => expect(world.steps).toHaveLength(3));
    expect(world.steps.map(({ x }) => x)).toEqual([21, 22, 22.5]);
    await aWhile();
    expect(world.steps).toHaveLength(3);
    expect(world.versions()).toEqual([5, 6, 7]);
    expect(world.asked()).toEqual(Array.from({ length: 4 }, () => ({ x: 22.5, y: 20 })));
    expect(navigateButton()).toHaveAttribute('aria-pressed', 'true');
  });

  it('turns the corners of the way the server gives', async () => {
    const corner = { x: 20, y: 20.5 };
    let legs: Point[] = [corner];
    const world = walkWorld({
      way: (to) => [...legs, to],
      onStep: () => {
        legs = [];
        return {};
      },
    });
    const { svg } = await openMap();
    goTo(svg, 0.5, 0.5);
    await waitFor(() => expect(world.steps).toEqual([corner, { x: 20.5, y: 20.5 }]));
  });

  it('goes up to a creature, within reach of it', async () => {
    const world = walkWorld({ others: [mobAt(21.9, 20, { entityKind: 'npc', name: 'diver' })] });
    const { svg } = await openMap();
    goTo(svg, 1.9, 0);
    await waitFor(() => expect(world.steps).toHaveLength(2));
    // Fists reach 0.3 m; it stops at nine tenths of that: 21.9 - 0.25 - 0.3 - 0.27.
    expect(world.steps[1]!.x).toBeCloseTo(21.08);
    await aWhile();
    expect(world.steps).toHaveLength(2);
  });

  it('says that there is no way, and posts nothing', async () => {
    const world = walkWorld({ way: () => null });
    const { svg } = await openMap();
    goTo(svg, 5, 0);
    expect(await screen.findByText('Stopped: no known way there')).toBeInTheDocument();
    expect(world.steps).toHaveLength(0);
  });

  it('waits for its turn between steps', async () => {
    const { world, release } = await walkHeld();
    const mouse = { entity: GOBLIN, controller: { kind: 'service', principal: 'microbe' } };
    world.changeArea({ set: { activeEntity: mouse } });
    release();
    await expectNoThirdStep(world);
    world.changeArea({ set: { activeEntity: { entity: ME } } });
    await waitFor(() => expect(world.steps.length).toBeGreaterThan(2));
  });

  it('takes the turns before Auto wait does', async () => {
    const { world, release } = await walkHeld();
    fireEvent.click(screen.getByRole('checkbox', { name: 'Auto' }));
    release();
    await waitFor(() => expect(world.steps.length).toBeGreaterThan(2));
    expect(world.steps[2]).toEqual({ x: 23, y: 20 });
  });

  it('waits for a creature that just appeared to be loaded', async () => {
    const { world, release } = await walkHeld();
    // The mock knows no such resource, so it stays unloaded.
    world.changeArea({ childrenAdded: [GOBLIN] });
    release();
    await expectNoThirdStep(world);
  });
});

describe('Navigate: with a mob in sight', () => {
  const seen = { id: GOBLIN, resourceKind: 'entity' };

  it('goes one step at a time to a point, in any direction', async () => {
    const world = walkWorld({ others: [mobAt(23, 23)] });
    const { svg } = await openMap();
    goTo(svg, 3, 4);
    await waitFor(() => expect(world.steps).toHaveLength(1));
    expect(world.steps[0]!.x).toBeCloseTo(20.6);
    expect(world.steps[0]!.y).toBeCloseTo(20.8);
    await aWhile();
    expect(world.steps).toHaveLength(1);
    expect(screen.queryByText(/Stopped/)).toBeNull();
  });

  it('says that a click is one step', async () => {
    walkWorld({ others: [mobAt(23, 23)] });
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(5, 0) });
    expect(await screen.findByText('One step: 1 m, 1 s')).toBeInTheDocument();
  });

  it('chases one that runs, wherever it is by then', async () => {
    const world = walkWorld({
      others: [mobAt(24, 20, { speed: 0.5 })],
      onStep: (index) => ({
        changes: [
          {
            ...seen,
            version: 2 + index,
            set: { position: { x: 24, y: 20 + Math.min(index + 1, 2) } },
          },
        ],
      }),
    });
    const { svg } = await openMap();
    goTo(svg, 4, 0);
    await waitFor(() => expect(world.steps.length).toBeGreaterThan(3));
    expect(world.asked().slice(0, 3)).toEqual([20, 21, 22].map((y) => ({ x: 24, y })));
    await aWhile();
    const { x, y } = world.steps.at(-1)!;
    expect(Math.hypot(24 - x, 22 - y)).toBeLessThanOrEqual(0.25 + 0.3 + 0.3);
  });

  it('stops the chase for another one, or where it was last seen', async () => {
    const other = mobAt(24, 26, { id: 'entity:other', name: 'orc' });
    const lost = { ...seen, version: 2, set: { remembered: true } };
    const comes = { id: other.id, resourceKind: 'entity', version: 2 };
    const world = walkWorld({
      others: [mobAt(21.9, 20), { ...other, remembered: true }],
      onStep: (index) => ({
        changes: index === 0 ? [lost] : [{ ...comes, set: { remembered: false } }],
      }),
    });
    const { svg } = await openMap();
    goTo(svg, 1.9, 0);
    await waitFor(() => expect(world.steps).toHaveLength(2));
    expect(await screen.findByText('Stopped: an orc is in sight')).toBeInTheDocument();
  });

  it('says when it got to where the creature was last seen', async () => {
    const lost = { ...seen, version: 2, set: { remembered: true } };
    walkWorld({ others: [mobAt(21.9, 20)], onStep: () => ({ changes: [lost] }) });
    const { svg } = await openMap();
    goTo(svg, 1.9, 0);
    expect(await screen.findByText('Stopped: goblin is out of sight')).toBeInTheDocument();
  });

  it('stops as far from a creature as chosen, with shorter steps as the two close in', async () => {
    // Both come at 1 m/s: 6 m apart, less 0.55 for their sizes, they are 3 m apart after 1.225 s.
    let mobX = 26;
    const world = walkWorld({
      others: [mobAt(mobX, 20, { speed: 1 })],
      onStep: (index) => {
        const from = index === 0 ? 20 : world.steps[index - 1]!.x;
        mobX -= world.steps[index]!.x - from;
        return {
          changes: [{ ...seen, version: 2 + index, set: { position: { x: mobX, y: 20 } } }],
        };
      },
    });
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    fireEvent.change(screen.getByLabelText('Stop at'), { target: { value: '3' } });
    fireEvent.click(svg, pixel(6, 0));
    await waitFor(() => expect(world.steps).toHaveLength(2));
    await aWhile();
    expect(world.steps).toHaveLength(2);
    expect(world.steps[0]!.x).toBeCloseTo(21);
    expect(mobX - world.steps[1]!.x - 0.55).toBeGreaterThan(2.9);
    expect(mobX - world.steps[1]!.x - 0.55).toBeLessThan(3.0001);
  });

  it.each([
    ['within the throwing range the server gives', [PEBBLE.id], 0.9 * THROW_RANGE],
    ['at reach with nothing to throw', [], 0.27],
  ])('stops %s', async (_, children, gap) => {
    const world = walkWorld({ me: { children }, others: [mobAt(28, 20), PEBBLE] });
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    fireEvent.change(screen.getByLabelText('Stop at'), { target: { value: 'throw' } });
    fireEvent.click(svg, pixel(8, 0));
    const x = 28 - 0.55 - gap;
    await waitFor(() => expect(world.steps.at(-1)?.x).toBeCloseTo(x), { timeout: 4000 });
    await aWhile();
    expect(world.steps.at(-1)!.x).toBeCloseTo(x);
  });

  it('is not one behind a wall, nor an npc', async () => {
    const npc = mobAt(18, 20, { id: 'entity:npc', entityKind: 'npc', name: 'diver' });
    const world = walkWorld({ others: [WALL, mobAt(24, 20), npc] });
    const { svg } = await openMap();
    goTo(svg, 0, 1.5);
    await waitFor(() =>
      expect(world.steps).toEqual([
        { x: 20, y: 21 },
        { x: 20, y: 21.5 },
      ]),
    );
  });
});

describe('Navigate: what stops it', () => {
  it('is a mob that comes into sight, before the next step', async () => {
    const arrives = { id: GOBLIN, resourceKind: 'entity', version: 2 };
    const world = walkWorld({
      others: [WALL, mobAt(24, 20)],
      onStep: () => ({ changes: [{ ...arrives, set: { position: { x: 18, y: 20 } } }] }),
    });
    const { svg } = await openMap();
    goTo(svg, 0, 4);
    expect(await screen.findByText('Stopped: a goblin is in sight')).toBeInTheDocument();
    await aWhile();
    expect(world.steps).toHaveLength(1);
  });

  it('is Esc, which leaves Navigate on; a second one turns it off', async () => {
    const { world, release } = await walkHeld();
    fireEvent.keyDown(screen.getByLabelText('Wait for'), { key: 'Escape' });
    release();
    await expectNoThirdStep(world);
    expect(navigateButton()).toHaveAttribute('aria-pressed', 'true');
    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(navigateButton()).toHaveAttribute('aria-pressed', 'false');
  });

  it('is an arrow key, which posts nothing while a step is in flight', async () => {
    const { world, release } = await walkHeld();
    fireEvent.keyDown(document.body, { key: 'ArrowUp' });
    release();
    await expectNoThirdStep(world);
  });

  it('is turning it off', async () => {
    const { world, release } = await walkHeld();
    fireEvent.click(navigateButton());
    release();
    await expectNoThirdStep(world);
  });

  it('is another click, which starts a new way', async () => {
    const { world, svg, release } = await walkHeld();
    fireEvent.click(svg, pixel(0, 5));
    release();
    await waitFor(() => expect(world.steps.length).toBeGreaterThan(2));
    expect(world.steps[2]!.x).toBeLessThan(22);
    expect(world.steps[2]!.y).toBeGreaterThan(20);
  });

  it('is being hurt', async () => {
    const { world, release } = await walkHeld();
    release({ set: { hp: 8 } });
    expect(await screen.findByText('Stopped: you were hurt')).toBeInTheDocument();
    await expectNoThirdStep(world);
  });

  it('is a step cut short', async () => {
    const { world, release } = await walkHeld();
    release({ set: { position: { x: 21.4, y: 20 } } });
    expect(await screen.findByText('Stopped: the step was cut short')).toBeInTheDocument();
    await expectNoThirdStep(world);
  });

  it('is a refused step, with the refusal shown', async () => {
    const { world, release } = await walkHeld();
    release({ refused: { status: 409, error: 'not the active one' } });
    expect(await screen.findByRole('alert')).toHaveTextContent('alice: not the active one');
    await expectNoThirdStep(world);
  });

  it('is the death of the character', async () => {
    const { world, release } = await walkHeld();
    release();
    world.changeArea({ childrenRemoved: [ME] });
    await expectNoThirdStep(world);
  });

  it('is leaving the area', async () => {
    const { world, unmount, release } = await walkHeld();
    unmount();
    release();
    await expectNoThirdStep(world);
  });
});

describe('Navigate: the preview', () => {
  function points(svg: Element) {
    return svg.querySelector('.way polyline')?.getAttribute('points') ?? null;
  }

  it('shows the way round walls with its length and time', async () => {
    walkWorld({ me: { speed: 2 }, way: (to) => [{ x: 20, y: 24 }, to] });
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(3, 0) });
    expect(await screen.findByText('9 m, 4.5 s')).toBeInTheDocument();
    expect(points(svg)).toBe('20,-20 20,-24 23,-20');
    fireEvent.pointerLeave(svg);
    expect(points(svg)).toBeNull();
  });

  it('asks once for a pointer that keeps moving, about where it came to rest', async () => {
    const world = walkWorld();
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    for (const east of [1, 2, 3, 4])
      fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(east, 0) });
    expect(await screen.findByText('4 m, 4 s')).toBeInTheDocument();
    expect(world.asked()).toEqual([{ x: 24, y: 20 }]);
  });

  it('drops the answer for a point the pointer has left', async () => {
    const slow = deferred<Point[]>();
    const world = walkWorld({ way: (to) => (to.x === 22 ? slow.promise : [to]) });
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(2, 0) });
    await waitFor(() => expect(world.asked()).toHaveLength(1));
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(0, 3) });
    expect(await screen.findByText('3 m, 3 s')).toBeInTheDocument();
    slow.resolve([{ x: 22, y: 20 }]);
    await aWhile();
    expect(points(svg)).toBe('20,-20 20,-23');
  });

  it('says when there is no way, and when a creature is within reach', async () => {
    const npc = mobAt(20.8, 20, { entityKind: 'npc', name: 'diver' });
    walkWorld({ others: [npc], way: () => null });
    const { svg } = await openMap();
    fireEvent.click(navigateButton());
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(5, 0) });
    expect(await screen.findByText('No known way there')).toBeInTheDocument();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(0.8, 0) });
    expect(await screen.findByText('diver is near enough')).toBeInTheDocument();
  });

  it('shows nothing when it is not my turn', async () => {
    const world = walkWorld({ active: GOBLIN });
    const { svg } = await openMap();
    goTo(svg, 3, 0);
    expect(screen.getByText('Waiting for your turn')).toBeInTheDocument();
    await aWhile();
    expect(world.asked()).toHaveLength(0);
    expect(world.steps).toHaveLength(0);
  });
});
