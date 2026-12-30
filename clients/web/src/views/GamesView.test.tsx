import { screen, within } from '@testing-library/react';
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
  {
    id: `game:${uuid(45)}`,
    resourceKind: 'game',
    version: 4,
    name: "Alice's old one",
    status: 'archived',
    closedBecause: 'died',
    owner: { sub: ALICE.id, username: ALICE.username },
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
      json(200, { items: games, page: 0, size: 50, total: 5 }),
    'GET /api/world/games/totals': () =>
      json(200, {
        items: [
          {
            game: games[1]!.id,
            totals: { mobsKilled: 1, areasGenerated: 3, metresTravelled: 312.4 },
          },
        ],
      }),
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

  it('says what was done in a game that has totals', async () => {
    renderAt('/games');
    await screen.findByText(/1 kill, 3 areas, 312.4 m travelled/);
    expect(row('My arena')).toHaveTextContent('1 kill, 3 areas');
    expect(row('Test area')).not.toHaveTextContent('kill');
  });

  it('reads a game without a status as open, and names no owner for a game nobody made', async () => {
    renderAt('/games');
    await screen.findByRole('link', { name: 'Old game' });
    expect(row('Old game')).toHaveTextContent('Open');
    expect(row('Old game')).not.toHaveTextContent('Made by');
  });

  function names(links: HTMLElement[]) {
    return links.map((link) => link.textContent);
  }

  it("has the user's own first, and folds away what is over or nobody plays", async () => {
    renderAt('/games');
    const summary = await screen.findByText('Inactive games (2)');
    const folded = summary.closest('details')!;
    expect(folded).not.toHaveAttribute('open');
    expect(names(within(folded).getAllByRole('link', { hidden: true }))).toEqual([
      "Alice's old one",
      "Bob's arena",
    ]);
    const shown = screen.getAllByRole('list').find((list) => !folded.contains(list))!;
    // An idle game of the user's own can be taken up again.
    expect(names(within(shown).getAllByRole('link'))).toEqual([
      'My arena',
      'Test area',
      'Old game',
    ]);
  });
});
