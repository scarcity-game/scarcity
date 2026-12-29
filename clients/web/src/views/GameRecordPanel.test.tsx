import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';

const UUID = '00000000-0000-4000-8000-000000000051';
const GAME = `game:${UUID}`;
const enc = encodeURIComponent;
const WALL = '2026-12-30T08:00:00Z';

const archived = {
  id: GAME,
  resourceKind: 'game',
  version: 9,
  children: [],
  name: 'Descent',
  status: 'archived',
  closedBecause: 'abandoned',
};

function serve(totals: () => Response) {
  mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () => json(200, archived),
    [`GET /api/world/games/${enc(GAME)}/aggregates`]: totals,
  });
  renderAt(`/games/${UUID}`);
}

beforeEach(() => storeTestSession({ token: 'jwt-alice' }));

describe('what is kept of a game', () => {
  it('shows an archived game’s totals and what happened in it, oldest first', async () => {
    serve(() =>
      json(200, {
        game: GAME,
        totals: { mobsKilled: 5, damageDealt: 41.23456, metresTravelled: 2312.4 },
        events: [
          { kind: 'depth', body: { depth: 1, area: 'Dungeon 2' }, time: 812.5, wallTime: WALL },
          { kind: 'bottom', body: { depth: 5, area: 'Graveyard' }, time: 900, wallTime: WALL },
          {
            kind: 'status',
            body: { status: 'closed', closedBecause: 'abandoned' },
            time: 950,
            wallTime: WALL,
          },
          { kind: 'eclipse', body: {}, time: 951, wallTime: WALL },
        ],
      }),
    );
    const panel = await screen.findByRole('region', { name: 'Totals' });
    expect(within(panel).getByText('Kills').nextSibling).toHaveTextContent('5');
    expect(within(panel).getByText('41.23')).toHaveAttribute('title', '41.23456');
    expect(within(panel).getByText('Travelled').nextSibling).toHaveTextContent('2.312 km');
    expect(within(panel).getByText('Damage taken').nextSibling).toHaveTextContent('0');
    const events = within(panel).getAllByRole('listitem');
    expect(events.map((event) => event.firstChild?.textContent)).toEqual([
      'Reached Dungeon 2',
      'Reached the bottom: Graveyard',
      'Closed: abandoned by its owner',
      'eclipse',
    ]);
    expect(events[0]).toHaveTextContent('at 13:33 game time');
  });

  it('leaves out totals nobody counted, of a game from before they were', async () => {
    const event = { kind: 'status', body: { status: 'archived' }, time: 9, wallTime: WALL };
    serve(() => json(200, { game: GAME, totals: {}, events: [event] }));
    const panel = await screen.findByRole('region', { name: 'Totals' });
    expect(within(panel).getByText('Archived')).toBeInTheDocument();
    expect(within(panel).queryByText('Kills')).toBeNull();
  });

  it('says so when they don’t load, and shows the rest of the page', async () => {
    serve(() => json(500, { error: 'down' }));
    expect(await screen.findByText(/Its totals didn’t load/)).toBeInTheDocument();
    expect(screen.getByText(/This game is archived/)).toBeInTheDocument();
  });
});
