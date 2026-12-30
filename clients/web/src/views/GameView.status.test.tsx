import { fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

function uuid(suffix: number): string {
  return `00000000-0000-4000-8000-0000000000${suffix}`;
}
const GAME = `game:${uuid(31)}`;
const AREA = `area:${uuid(32)}`;
const enc = encodeURIComponent;
const GAME_PATH = `/games/${uuid(31)}`;
const MINE = { sub: ALICE.id, username: ALICE.username };
const ABANDON = `POST /api/world/games/${enc(GAME)}/abandon`;

const area = { id: AREA, resourceKind: 'area', version: 1, children: [], name: 'Arena', time: 0 };

function game(fields: Record<string, unknown> = {}) {
  return { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'Arena', ...fields };
}

function serve(gameBody: Record<string, unknown>, abandon?: () => Response) {
  return mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () => json(200, gameBody),
    [`GET /api/world/resources?type=area&game=${enc(GAME)}&size=50&page=0`]: () =>
      json(200, { items: [area], page: 0, size: 50, total: 1 }),
    ...(abandon ? { [ABANDON]: abandon } : {}),
  });
}

function statusPanel() {
  return screen.findByRole('region', { name: 'Game status' });
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

describe('the game page shows the game status', () => {
  it('reads a game without a status as open, and offers no abandon to someone else', async () => {
    serve(game({ owner: { sub: 'someone-else', username: 'bob' } }));
    renderAt(GAME_PATH);
    const panel = await statusPanel();
    expect(panel).toHaveTextContent('Status: Open · Made by bob');
    expect(within(panel).queryByRole('button', { name: 'Abandon game' })).toBeNull();
    const path = `${GAME_PATH}/areas/${uuid(32)}`;
    expect(within(panel).getByRole('link', { name: 'Enter' })).toHaveAttribute('href', path);
  });

  it('says why a closed game was closed', async () => {
    serve(game({ status: 'closed', closedBecause: 'idle', owner: MINE }));
    renderAt(GAME_PATH);
    const panel = await statusPanel();
    expect(panel).toHaveTextContent('Status: Closed: nobody played it for 30 days');
    expect(within(panel).queryByRole('button', { name: 'Abandon game' })).toBeNull();
    expect(within(panel).queryByRole('link', { name: 'Enter' })).toBeNull();
  });
});

describe('a game its character died in', () => {
  it('shows how it went, and looks for no player however many areas it has', async () => {
    const time = 62.34567;
    const result = { character: 'alice', race: 'human', depth: 0, level: 1.25, kills: 0, time };
    const children = [AREA, `area:${uuid(33)}`];
    const api = serve(
      game({ status: 'closed', closedBecause: 'died', result, children, owner: MINE }),
    );
    renderAt(GAME_PATH);
    const panel = await screen.findByRole('region', { name: 'Result' });
    expect(panel).toHaveTextContent('alice died');
    expect(panel).toHaveTextContent('Killed byunknown');
    expect(within(panel).getByText('1:02')).toHaveAttribute('title', '62.34567 s');
    expect(within(panel).getByText('1 (25% to 2)')).toHaveAttribute('title', '1.25');
    expect(await screen.findByRole('link', { name: 'Arena' })).toBeInTheDocument();
    expect(api.requests.filter((request) => request.path.includes('entityKind'))).toEqual([]);
    expect(screen.queryByText(/Looking for the area/)).toBeNull();
  });
});

describe('the owner abandons their game', () => {
  it('asks first, and Cancel posts nothing', async () => {
    const api = serve(game({ status: 'open', owner: MINE }));
    renderAt(GAME_PATH);
    const panel = await statusPanel();
    expect(panel).toHaveTextContent('Made by you');
    fireEvent.click(within(panel).getByRole('button', { name: 'Abandon game' }));
    const confirm = within(panel).getByRole('group', { name: 'Abandon this game' });
    expect(confirm).toHaveTextContent('nobody can play it again');
    fireEvent.click(within(confirm).getByRole('button', { name: 'Cancel' }));
    expect(within(panel).getByRole('button', { name: 'Abandon game' })).toBeInTheDocument();
    expect(api.requests.filter((request) => request.method === 'POST')).toHaveLength(0);
  });

  it('closes the game and shows it closed', async () => {
    const closed = game({
      version: 3,
      status: 'closed',
      closedBecause: 'abandoned',
      owner: MINE,
    });
    const api = serve(game({ status: 'idle', owner: MINE }), () => json(200, closed));
    renderAt(GAME_PATH);
    const panel = await statusPanel();
    expect(panel).toHaveTextContent('Status: Idle');
    fireEvent.click(within(panel).getByRole('button', { name: 'Abandon game' }));
    fireEvent.click(within(panel).getByRole('button', { name: 'Abandon' }));
    expect(await within(panel).findByText('Closed: abandoned by its owner')).toBeInTheDocument();
    expect(within(panel).queryByRole('button', { name: /Abandon/ })).toBeNull();
    const post = api.requests.find((request) => request.method === 'POST');
    expect(post?.headers.get('Authorization')).toBe('Bearer jwt-alice');
  });

  it("shows the server's refusal and keeps the control", async () => {
    serve(game({ owner: MINE }), () => json(409, { error: `${GAME} is already over` }));
    renderAt(GAME_PATH);
    const panel = await statusPanel();
    fireEvent.click(within(panel).getByRole('button', { name: 'Abandon game' }));
    fireEvent.click(within(panel).getByRole('button', { name: 'Abandon' }));
    expect(await within(panel).findByRole('alert')).toHaveTextContent('already over');
    expect(within(panel).getByRole('button', { name: 'Abandon' })).toBeEnabled();
  });
});
