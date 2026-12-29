import { fireEvent, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Score } from '../api/scores.ts';
import { ALICE, json, mockApi, problem, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';

function uuid(suffix: number): string {
  return `00000000-0000-4000-8000-0000000000${suffix}`;
}
const GAME = `game:${uuid(61)}`;
const DIED_AT = '2026-12-24T18:00:00.123Z';

const mine: Score = {
  game: GAME,
  owner: { sub: ALICE.id, username: 'alice' },
  result: {
    character: 'Alia',
    race: 'human',
    characterClass: 'fighter',
    background: 'adventurer',
    depth: 4,
    level: 3.2512345678,
    kills: 21,
    killedBy: { prototype: 'goblin', name: 'goblin' },
    time: 3725.123456,
  },
  won: false,
  endedAt: DIED_AT,
};
const bobs: Score = {
  game: `game:${uuid(62)}`,
  owner: { sub: 'bob-sub', username: 'bob' },
  result: { character: 'Brak', race: 'human', depth: 0, level: 1, kills: 0, time: 12 },
  won: false,
  endedAt: DIED_AT,
};

function serve(pages: Score[][], more: Parameters<typeof mockApi>[0] = {}) {
  const total = pages.flat().length;
  const size = pages[0]!.length || 50;
  const routes = pages.map((items, page) => [
    `GET /api/world/scores?page=${page}`,
    () => json(200, { items, page, size, total }),
  ]);
  return mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    ...(Object.fromEntries(routes) as Parameters<typeof mockApi>[0]),
    ...more,
  });
}

async function rowOf(character: string): Promise<HTMLElement> {
  return (await screen.findByRole('link', { name: character })).closest('tr')!;
}

function cells(row: HTMLElement): (string | null)[] {
  return within(row)
    .getAllByRole('cell')
    .map((cell) => cell.textContent);
}

beforeEach(() => {
  storeTestSession({ token: 'jwt-alice' });
});

describe('the high scores', () => {
  it('shows every value the order goes by, in the order of the server, the exact ones on hover', async () => {
    serve([[mine, bobs]]);
    renderAt('/scores');
    const row = await rowOf('Alia');
    const died = new Date(DIED_AT).toLocaleString([], { dateStyle: 'medium', timeStyle: 'short' });
    expect(cells(row)).toEqual([
      ...['1', 'Alia', 'alice (you)', 'human fighter', '4', '3 (25% to 4)', '21', 'goblin'],
      ...['1:02:05', died],
    ]);
    expect(within(row).getByText('3 (25% to 4)')).toHaveAttribute('title', '3.2512345678');
    expect(within(row).getByText('1:02:05')).toHaveAttribute('title', '3725.123456 s');
    expect(within(row).getByText(died)).toHaveAttribute('title', DIED_AT);
    expect(cells(await rowOf('Brak')).slice(0, 8)).toEqual([
      ...['2', 'Brak', 'bob', 'human', '0', '1 (0% to 2)', '0', 'unknown'],
    ]);
    expect(screen.queryByRole('navigation', { name: 'Pages' })).toBeNull();
  });

  it('counts the ranks on over the pages, each with its own URL', async () => {
    serve([[mine], [bobs]]);
    renderAt('/scores');
    await rowOf('Alia');
    const pages = screen.getByRole('navigation', { name: 'Pages' });
    expect(pages).toHaveTextContent('Page 1 of 2');
    expect(within(pages).queryByRole('link', { name: 'Previous' })).toBeNull();
    fireEvent.click(within(pages).getByRole('link', { name: 'Next' }));
    expect(cells(await rowOf('Brak'))[0]).toBe('2');
    expect(screen.queryByRole('link', { name: 'Next' })).toBeNull();
    expect(screen.getByRole('link', { name: 'Previous' })).toHaveAttribute(
      'href',
      '/scores?page=1',
    );
  });

  it('says when nobody has died yet', async () => {
    serve([[]]);
    renderAt('/scores');
    expect(await screen.findByText('No descent has ended yet.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).toBeNull();
  });

  it('shows the error when the scores cannot be read', async () => {
    serve([[]], { 'GET /api/world/scores?page=0': () => problem(500) });
    const { container } = renderAt('/scores');
    await vi.waitFor(() => expect(container.querySelector('.form-error')).not.toBeNull());
    expect(screen.queryByText('Loading scores…')).toBeNull();
  });
});

describe('the summary of a score', () => {
  it('opens from the row, for an archived game with no areas too, and leads back', async () => {
    const archived = {
      ...{ id: GAME, resourceKind: 'game', version: 9, children: [], name: 'Descent' },
      ...{ status: 'archived', closedBecause: 'died', statusAt: DIED_AT },
      ...{ owner: mine.owner, result: mine.result },
    };
    const api = serve([[mine]], {
      [`GET /api/world/resources/${encodeURIComponent(GAME)}`]: () => json(200, archived),
      [`GET /api/world/games/${encodeURIComponent(GAME)}/aggregates`]: () =>
        json(200, { game: GAME, totals: {}, events: [] }),
    });
    renderAt('/scores');
    fireEvent.click(await screen.findByRole('link', { name: 'Alia' }));
    const panel = await screen.findByRole('region', { name: 'Result' });
    expect(panel).toHaveTextContent('Alia, human fighter, adventurer');
    expect(panel).toHaveTextContent('Killed bygoblin');
    expect(panel).toHaveTextContent('Deepest floor4');
    expect(panel).toHaveTextContent('Kills21');
    expect(panel.querySelector('time')).toHaveAttribute('datetime', DIED_AT);
    expect(screen.getByText(/its areas and their log have been deleted/)).toBeInTheDocument();
    expect(within(panel).getByRole('link', { name: 'High scores' })).toHaveAttribute(
      'href',
      '/scores',
    );
    expect(api.unmatched).toEqual([]);
  });
});
