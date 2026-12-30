import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const SPECTATOR = 'entity:00000000-0000-4000-8000-000000000006';
const enc = encodeURIComponent;
const AREA_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000002';

const mine = { kind: 'user', sub: ALICE.id };
const area = {
  id: AREA,
  resourceKind: 'area',
  version: 3,
  children: [SPECTATOR],
  name: 'Arena',
  time: 10.0,
  activeEntity: { entity: SPECTATOR, controller: mine, since: 0 },
};
const spectator = {
  id: SPECTATOR,
  resourceKind: 'entity',
  version: 5,
  children: [],
  entityKind: 'player',
  prototype: 'spectator',
  name: 'spectator',
  position: { x: 20, y: 20 },
  radius: 0.3,
  speed: 1,
  stepReach: 5,
  vision: 10,
  damageable: false,
  actions: ['step', 'wait'],
  controller: mine,
};

function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
  mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources?type=game`]: () => page([]),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'G' }),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, area),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () => page([spectator]),
  });
});
afterEach(() => vi.unstubAllGlobals());

async function openArea() {
  renderAt(AREA_PATH);
  await screen.findByRole('heading', { level: 1, name: 'Arena' });
  const frame = await screen.findByRole('region', { name: 'Your entity' });
  act(() => StubWebSocket.last.open());
  return frame;
}

function region(name: string) {
  return screen.queryByRole('region', { name });
}

function centre() {
  return screen.getByRole('button', { name: 'Centre' });
}

describe('the controls for my entity: the frame and the bar', () => {
  it('frames my entity with its turn, speed, reach and vision', async () => {
    const frame = await openArea();
    expect(within(frame).getByText('spectator')).toBeInTheDocument();
    expect(within(frame).getByText('Your turn')).toBeInTheDocument();
    expect(within(frame).getByText('1 m/s')).toBeInTheDocument();
    expect(within(frame).getByText('5 m')).toBeInTheDocument();
    expect(within(frame).getByText('10 m')).toBeInTheDocument();
    expect(within(frame).queryByText('HP')).toBeNull();
  });

  it('has a button per action it can do, and those of what it carries', async () => {
    await openArea();
    const bar = screen.getByRole('toolbar', { name: 'Actions' });
    expect(within(bar).getByRole('button', { name: 'Go to' })).toHaveAccessibleDescription(
      'nothing selected',
    );
    expect(within(bar).queryByRole('button', { name: 'Strike' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Wait' })).toBeEnabled();
    const views = screen.getByRole('toolbar', { name: 'View' });
    expect(within(views).getByRole('button', { name: 'Inventory' })).toBeInTheDocument();
    expect(within(views).getByRole('button', { name: 'Equipment' })).toBeInTheDocument();
  });

  it('opens windows beside each other, and closes them by button, ✕ or Esc', async () => {
    await openArea();
    const inventory = screen.getByRole('button', { name: 'Inventory' });
    fireEvent.click(inventory);
    expect(inventory).toHaveAttribute('aria-expanded', 'true');
    fireEvent.keyDown(document.body, { key: '3' });
    expect(region('Inventory')).toHaveTextContent('Carrying nothing.');
    expect(region('Equipment')).toHaveTextContent('can wear nothing');
    fireEvent.click(inventory);
    expect(region('Inventory')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Close Equipment' }));
    expect(region('Equipment')).toBeNull();
    fireEvent.click(inventory);
    fireEvent.keyDown(document.body, { key: 'Escape' });
    expect(region('Inventory')).toBeNull();
  });

  it('floats a window that is dragged by its title, and remembers where', async () => {
    await openArea();
    fireEvent.click(screen.getByRole('button', { name: 'Inventory' }));
    const title = within(region('Inventory')!).getByRole('heading', { name: 'Inventory' });
    drag(title, [2, 0]);
    expect(region('Inventory')).not.toHaveClass('floating');
    drag(title, [200, 100]);
    expect(region('Inventory')).toHaveClass('floating');
    const kept = window.localStorage.getItem('scarcity.windows.v1');
    expect(JSON.parse(kept!)).toEqual({ inventory: { x: 200, y: 100 } });
    fireEvent.doubleClick(title);
    expect(region('Inventory')).not.toHaveClass('floating');
  });
});

/** Takes `title` at the corner of the page, which is 1000 x 600 px, and lets go so far from there. */
function drag(title: HTMLElement, [clientX, clientY]: [number, number]) {
  const page = { left: 0, top: 0, width: 1000, height: 600 } as DOMRect;
  document.querySelector('.app-main')!.getBoundingClientRect = () => page;
  const pointer = { pointerId: 1, button: 0 };
  fireEvent.pointerDown(title, { ...pointer, clientX: 0, clientY: 0 });
  fireEvent.pointerMove(title, { ...pointer, clientX, clientY });
  fireEvent.pointerUp(title, pointer);
}

describe('the controls for my entity: the camera', () => {
  it('follows my entity, framed to its vision', async () => {
    await openArea();
    expect(centre()).toHaveAttribute('aria-pressed', 'true');
    const svg = screen.getByRole('img', { name: 'Room' });
    expect(svg.getAttribute('viewBox')).toBe('10 -30 20 20');
  });

  it('stops following on a pan and centres again on Centre', async () => {
    await openArea();
    const svg = screen.getByRole('img', { name: 'Room' });
    fireEvent.pointerDown(svg, { pointerId: 1, button: 0, clientX: 50, clientY: 50 });
    fireEvent.pointerMove(svg, { pointerId: 1, clientX: 90, clientY: 50 });
    fireEvent.pointerUp(svg, { pointerId: 1, clientX: 90, clientY: 50 });
    expect(centre()).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(centre());
    expect(centre()).toHaveAttribute('aria-pressed', 'true');
  });
});
