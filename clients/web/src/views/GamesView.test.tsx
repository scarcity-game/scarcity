import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';

function uuid(suffix: number): string {
  return `00000000-0000-4000-8000-0000000000${suffix}`;
}

const games = [
  { id: `game:${uuid(41)}`, resourceKind: 'game', version: 2, name: 'Test area', status: 'open' },
  {
    id: `game:${uuid(42)}`,
    resourceKind: 'game',
    version: 3,
    name: 'My arena',
    status: 'idle',
    owner: { sub: ALICE.id, username: ALICE.username },
  },
  {
    id: `game:${uuid(43)}`,
    resourceKind: 'game',
    version: 4,
    name: "Bob's arena",
    status: 'closed',
    closedBecause: 'abandoned',
    owner: { sub: 'bob-sub', username: 'bob' },
  },
  { id: `game:${uuid(44)}`, resourceKind: 'game', version: 1, name: 'Old game' },
];

function row(name: string): HTMLElement {
  return screen.getByRole('link', { name }).closest('li')!;
}

beforeEach(() => {
  storeTestSession({ token: 'jwt-alice' });
  mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    'GET /api/world/resources?type=game': () =>
      json(200, { items: games, page: 0, size: 50, total: 4 }),
  });
});

describe('the games list', () => {
  it('shows each game with its status and who made it', async () => {
    renderAt('/games');
    await screen.findByRole('link', { name: 'My arena' });
    expect(row('Test area')).toHaveTextContent(/Test area\s*Open\s*game:/);
    expect(row('My arena')).toHaveTextContent('Idle · Made by you');
    expect(row("Bob's arena")).toHaveTextContent('Closed: abandoned by its owner · Made by bob');
  });

  it('reads a game without a status as open, and names no owner for a game nobody made', async () => {
    renderAt('/games');
    await screen.findByRole('link', { name: 'Old game' });
    expect(row('Old game')).toHaveTextContent('Open');
    expect(row('Old game')).not.toHaveTextContent('Made by');
  });
});
