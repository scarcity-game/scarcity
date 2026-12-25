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
  pixel,
  stubSocket,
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

describe('Navigate: what prevents it', () => {
  it('is a mob in sight, which is named', async () => {
    const world = walkWorld({ others: [mobAt(23, 23)] });
    const { svg } = await openMap();
    goTo(svg, 3, 0);
    expect(screen.getByText("You can't navigate: a goblin is in sight")).toBeInTheDocument();
    await aWhile();
    expect(world.steps).toHaveLength(0);
    expect(world.asked()).toHaveLength(0);
  });

  it('is not a mob behind a wall, nor an npc', async () => {
    const npc = mobAt(18, 20, { id: 'entity:npc', entityKind: 'npc', name: 'diver' });
    const world = walkWorld({ others: [WALL, mobAt(24, 20), npc] });
    const { svg } = await openMap();
    goTo(svg, 0, 0.5);
    await waitFor(() => expect(world.steps).toEqual([{ x: 20, y: 20.5 }]));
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
    expect(await screen.findByText('diver is within reach')).toBeInTheDocument();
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
