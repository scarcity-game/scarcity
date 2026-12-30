import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { fakePopup } from '../test/fakePopup.ts';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const PILLAR = 'entity:00000000-0000-4000-8000-000000000003';
const MOUSE = 'entity:00000000-0000-4000-8000-000000000004';
const enc = encodeURIComponent;
const AREA_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000002';

const area = {
  ...{ id: AREA, resourceKind: 'area', version: 3, children: [PILLAR, MOUSE] },
  ...{ name: 'Test room', time: 12.5, depth: 1 },
};
const pillar = {
  ...{ id: PILLAR, resourceKind: 'entity', version: 1, children: [] },
  ...{ entityKind: 'fixed', prototype: 'pillar', name: 'pillar', position: { x: 5, y: 4 } },
  ...{ mass: 6360000.0, radius: 0.5, overlap: false, damageable: true, hp: 100.0 },
};
const mouse = {
  ...{ id: MOUSE, resourceKind: 'entity', version: 7, children: [] },
  ...{ entityKind: 'mob', prototype: 'mouse', name: 'mouse', position: { x: 2, y: 2 } },
  ...{ mass: 20.0, radius: 0.04, speed: 0.5, overlap: false, damageable: true, hp: 3.0 },
  behaviour: { kind: 'random' },
};
function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

function mockWorld() {
  const game = { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'G' };
  return mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () => json(200, game),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, area),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () => page([pillar, mouse]),
  });
}

async function openArea() {
  mockWorld();
  const { container } = renderAt(AREA_PATH);
  await screen.findByRole('heading', { level: 1, name: 'Test room' }, { timeout: 4000 });
  await waitFor(() =>
    expect(container.querySelector(`[data-entity-id="${MOUSE}"]`)).not.toBeNull(),
  );
  const mark = container.querySelector(`[data-entity-id="${MOUSE}"]`) as Element;
  return { container, mark };
}

function selected() {
  return screen.queryByRole('region', { name: 'Selected' });
}

function titleOf(panel: HTMLElement | null) {
  return panel?.querySelector('.window-title, .entity-panel-title')?.textContent;
}

function fact(scope: HTMLElement, label: string) {
  return scope.querySelector(`[data-fact="${label}"] dd`)?.textContent;
}

describe('area view selection', () => {
  it('draws no labels, and lists what is in the area', async () => {
    const { container } = await openArea();
    expect(container.querySelector('.room-svg text')).toBeNull();
    const nearby = within(screen.getByRole('region', { name: 'Nearby' }));
    expect(nearby.getByRole('button', { name: 'mouse' })).toBeInTheDocument();
    expect(selected()).toBeNull();
  });

  it('shows the entity panel as a card on hover, and hides it on leave', async () => {
    const { mark } = await openArea();
    fireEvent.pointerEnter(mark);
    const card = screen.getByRole('tooltip');
    expect(titleOf(card)).toBe('mouse');
    expect(fact(card, 'hp')).toBe('3');
    expect(fact(card, 'mass')).toBeUndefined(); // the card can't be unfolded
    fireEvent.pointerLeave(mark);
    expect(screen.queryByRole('tooltip')).toBeNull();
  });

  it('opens a window on what is clicked, or picked from the list, and Esc closes it', async () => {
    const { mark } = await openArea();
    fireEvent.click(mark);
    expect(titleOf(selected())).toBe('mouse');
    expect(fact(selected()!, 'mass')).toBe('20 g');
    expect(within(selected()!).getByRole('button', { name: 'Follow' })).toBeInTheDocument();
    const nearby = within(screen.getByRole('region', { name: 'Nearby' }));
    fireEvent.click(nearby.getByRole('button', { name: 'pillar' }));
    expect(fact(selected()!, 'hp')).toBe('100');
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(selected()).toBeNull();
  });

  it('keeps one open beside the next', async () => {
    const { mark } = await openArea();
    fireEvent.click(mark);
    fireEvent.click(within(selected()!).getByRole('button', { name: 'Keep' }));
    const nearby = within(screen.getByRole('region', { name: 'Nearby' }));
    fireEvent.click(nearby.getByRole('button', { name: 'pillar' }));
    expect(titleOf(selected())).toBe('pillar');
    expect(titleOf(screen.getByRole('region', { name: 'mouse' }))).toBe('mouse');
  });

  it('keeps one in its browser window, whatever is selected next and closed with Esc', async () => {
    const popup = fakePopup();
    const { mark } = await openArea();
    fireEvent.click(mark);
    fireEvent.click(screen.getByRole('button', { name: 'Selected in its own browser window' }));
    expect(fact(popup.document.body, 'mass')).toBe('20 g');
    const nearby = within(screen.getByRole('region', { name: 'Nearby' }));
    fireEvent.click(nearby.getByRole('button', { name: 'pillar' }));
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(selected()).toBeNull();
    expect(popup.close).not.toHaveBeenCalled();
    expect(fact(popup.document.body, 'mass')).toBe('20 g');
  });

  it('clears the selection on a click on the empty map', async () => {
    const { mark } = await openArea();
    fireEvent.click(mark);
    expect(titleOf(selected())).toBe('mouse');
    fireEvent.click(screen.getByRole('img', { name: 'Room' }));
    expect(selected()).toBeNull();
  });
});
