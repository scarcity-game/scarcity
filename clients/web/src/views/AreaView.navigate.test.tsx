import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Point } from '../resources/fields.ts';
import { deferred } from '../test/mockApi.ts';
import {
  goTo,
  GOBLIN,
  ME,
  mobAt,
  openMap,
  PEBBLE,
  pixel,
  stubSocket,
  walkWorld,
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

describe('going somewhere', () => {
  it('asks to go to the same place for as long as there is more, once a turn', async () => {
    const world = walkWorld();
    const { svg } = await openMap();
    goTo(svg, 2.5, 0);
    await waitFor(() => expect(world.goes()).toHaveLength(3));
    await aWhile();
    expect(world.goes()).toEqual(Array.from({ length: 3 }, () => ({ to: { x: 22.5, y: 20 } })));
    expect(world.versions()).toEqual([5, 6, 7]);
    expect(screen.queryByText(/Stopped/)).toBeNull();
  });

  it.each([
    [/to strike/, [], { distance: 'strike' }],
    ['3 m', [], { distance: 3 }],
    [/to throw/, [PEBBLE.id], { distance: 'throw', item: PEBBLE.id }],
    [/to throw/, [], { distance: 'strike' }],
  ])('goes up to a creature with the distance chosen, %s', async (click, children, near) => {
    const world = walkWorld({ me: { children }, others: [mobAt(23, 20), PEBBLE] });
    const { svg } = await openMap();
    fireEvent.click(screen.getByRole('button', { name: 'Settings: Go to' }));
    fireEvent.click(screen.getByRole('radio', { name: click }));
    goTo(svg, 3, 0);
    await waitFor(() => expect(world.goes()).toHaveLength(3));
    expect(world.goes()[2]).toEqual({ to: GOBLIN, ...near });
  });

  it('says what to pick up on the way, as the settings of Collect have it', async () => {
    const world = walkWorld({ me: { actions: ['step', 'pick-up'] } });
    const { svg } = await openMap();
    fireEvent.click(screen.getByRole('button', { name: 'Settings: Collect' }));
    for (const kind of ['What is made to be thrown', 'Jewellery', 'Armour and shields'])
      fireEvent.click(screen.getByRole('checkbox', { name: kind }));
    goTo(svg, 1, 0);
    await waitFor(() => expect(world.picks()).toEqual([['potion', 'armour']]));
  });

  it('collects by its key until there is nothing left, and says so', async () => {
    const stash = {
      ...{ id: 'entity:stash', resourceKind: 'entity', version: 1, children: [], name: 'stash' },
      ...{ entityKind: 'fixed', prototype: 'stash', position: { x: 22, y: 20 }, radius: 0.25 },
    };
    const world = walkWorld({
      me: { actions: ['step', 'pick-up'] },
      others: [stash],
      onStep: (index) => (index === 1 ? { ended: 'nothing-left' } : {}),
    });
    await openMap();
    fireEvent.keyDown(document.body, { key: 'o' });
    await screen.findByText('Stopped: nothing left to collect');
    expect(world.goes()).toEqual([{ to: 'loot' }, { to: 'loot' }]);
    expect(world.picks()[0]).toEqual(['throwable', 'potion', 'jewellery']);
  });

  it('draws what is left of the way while it walks', async () => {
    const { world, release } = await walkHeld();
    expect(screen.getByText('7 m, 7 s to go; Esc to stop')).toBeInTheDocument();
    release({ ended: 'arrived' });
    await expectNoThirdStep(world);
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

describe('what stops a walk', () => {
  it.each([
    ['no-way', 'no known way there'],
    ['blocked', 'something is in the way'],
    ['gone', 'it is gone'],
    ['out-of-sight', 'goblin is out of sight'],
    ['hurt', 'you were hurt'],
    ['mob-in-sight', 'an orc is in sight'],
    ['cut-short', 'the step was cut short'],
  ] as const)('is told in words: %s', async (ended, words) => {
    const orc = mobAt(24, 26, { id: 'entity:orc', name: 'orc' });
    const mob = ended === 'mob-in-sight' ? orc.id : undefined;
    const world = walkWorld({ others: [mobAt(24, 20), orc], onStep: () => ({ ended, mob }) });
    const { svg } = await openMap();
    goTo(svg, 4, 0);
    expect(await screen.findByText(`Stopped: ${words}`)).toBeInTheDocument();
    await aWhile();
    expect(world.goes()).toHaveLength(1);
  });

  it.each(['arrived', 'one-step'] as const)('needs no words when it is %s', async (ended) => {
    const world = walkWorld({ onStep: () => ({ ended }) });
    const { svg } = await openMap();
    goTo(svg, 4, 0);
    await waitFor(() => expect(world.goes()).toHaveLength(1));
    await waitFor(() => expect(screen.queryByText(/to go; Esc to stop|On the way/)).toBeNull());
    await aWhile();
    expect(world.goes()).toHaveLength(1);
    expect(screen.queryByText(/Stopped/)).toBeNull();
  });

  it('names a mob that is only loaded after the answer', async () => {
    const orc = mobAt(24, 26, { id: 'entity:orc', name: 'orc', remembered: true });
    const seen = { id: orc.id, resourceKind: 'entity', version: 2, set: { remembered: false } };
    walkWorld({
      others: [orc],
      onStep: () => ({ ended: 'mob-in-sight', mob: orc.id, changes: [seen] }),
    });
    const { svg } = await openMap();
    goTo(svg, 0, 4);
    expect(await screen.findByText('Stopped: an orc is in sight')).toBeInTheDocument();
  });

  it('is Esc, from a form field too', async () => {
    const { world, release } = await walkHeld();
    fireEvent.keyDown(screen.getByLabelText('Wait for'), { key: 'Escape' });
    release();
    await expectNoThirdStep(world);
  });

  it('is an arrow key, which posts nothing while a step is in flight', async () => {
    const { world, release } = await walkHeld();
    fireEvent.keyDown(document.body, { key: 'ArrowUp' });
    release();
    await expectNoThirdStep(world);
  });

  it('is the button that says so', async () => {
    const { world, release } = await walkHeld();
    fireEvent.click(screen.getByRole('button', { name: 'Stop' }));
    release();
    await expectNoThirdStep(world);
  });

  it('is another right click, which starts a new way', async () => {
    const { world, svg, release } = await walkHeld();
    goTo(svg, 0, 5);
    release();
    await waitFor(() => expect(world.steps.length).toBeGreaterThan(2));
    expect(world.goes()[2]).toEqual({ to: { x: 21, y: 25 } });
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

describe('the way under the pointer', () => {
  function points(svg: Element) {
    return svg.querySelector('.way polyline')?.getAttribute('points') ?? null;
  }

  it('shows the way round walls with its length and time', async () => {
    walkWorld({ me: { speed: 2 }, way: (to) => [{ x: 20, y: 24 }, to] });
    const { svg } = await openMap();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(3, 0) });
    expect(await screen.findByText('9 m, 4.5 s')).toBeInTheDocument();
    expect(points(svg)).toBe('20,-20 20,-24 23,-20');
    fireEvent.pointerLeave(svg);
    expect(points(svg)).toBeNull();
  });

  it('asks once for a pointer that keeps moving, about where it came to rest', async () => {
    const world = walkWorld();
    const { svg } = await openMap();
    for (const east of [1, 2, 3, 4])
      fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(east, 0) });
    expect(await screen.findByText('4 m, 4 s')).toBeInTheDocument();
    expect(world.asked()).toEqual([{ x: '24', y: '20' }]);
  });

  it('drops the answer for a point the pointer has left', async () => {
    const slow = deferred<Point[]>();
    const world = walkWorld({ way: (to) => (to.x === 22 ? slow.promise : [to]) });
    const { svg } = await openMap();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(2, 0) });
    await waitFor(() => expect(world.asked()).toHaveLength(1));
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(0, 3) });
    expect(await screen.findByText('3 m, 3 s')).toBeInTheDocument();
    slow.resolve([{ x: 22, y: 20 }]);
    await aWhile();
    expect(points(svg)).toBe('20,-20 20,-23');
  });

  it('says when a walk is only one step now', async () => {
    walkWorld({ others: [mobAt(23, 23)], way: () => [{ x: 21, y: 20 }], oneStep: true });
    const { svg } = await openMap();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(5, 0) });
    expect(await screen.findByText('One step: 1 m, 1 s')).toBeInTheDocument();
  });

  it('says when there is no way, and when a creature is within reach', async () => {
    const npc = mobAt(20.8, 20, { entityKind: 'npc', name: 'hermit' });
    const world = walkWorld({ others: [npc], way: (to) => (to.x === 20.8 ? [] : null) });
    const { svg } = await openMap();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(5, 0) });
    expect(await screen.findByText('No known way there')).toBeInTheDocument();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(0.8, 0) });
    expect(await screen.findByText('hermit is near enough')).toBeInTheDocument();
    expect(world.asked().at(-1)).toEqual({ to: npc.id, distance: 'strike' });
  });

  it('does not show when it is not my turn, and a walk waits for it', async () => {
    const world = walkWorld({ active: GOBLIN });
    const { svg } = await openMap();
    fireEvent.pointerMove(svg, { pointerId: 1, ...pixel(3, 0) });
    await act(() => new Promise((resolve) => setTimeout(resolve, 250)));
    expect(world.asked()).toHaveLength(0);
    goTo(svg, 1, 0);
    await aWhile();
    expect(world.steps).toHaveLength(0);
    world.changeArea({ set: { activeEntity: { entity: ME } } });
    await waitFor(() => expect(world.steps).toEqual([{ x: 21, y: 20 }]));
  });
});
