import { fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { json, ALICE, mockApi, storeTestSession } from '../test/mockApi.ts';
import type { RecordedRequest } from '../test/mockApi.ts';
import { currentLocation, renderAt } from '../test/renderAt.tsx';

const character = {
  ...{ races: ['human', 'dwarf'], characterClasses: ['fighter'], backgrounds: ['adventurer'] },
  defaultChoice: { race: 'human', characterClass: 'fighter', background: 'adventurer' },
  maxNameLength: 32,
};
const PROFILES = {
  profiles: [
    { name: 'labyrinth', options: { size: 3 } },
    { name: 'descent', options: { character } },
  ],
};
const GAME_UUID = '00000000-0000-4000-8000-0000000000aa';
const MADE = { game: `game:${GAME_UUID}`, area: 'area:x', entity: 'entity:y' };
const base = {
  'GET /api/auth/me': () => json(200, ALICE),
  'GET /api/world/games/profiles': () => json(200, PROFILES),
};

beforeEach(() => storeTestSession({ token: 'jwt-alice' }));
afterEach(() => vi.unstubAllGlobals());

function submit() {
  return fireEvent.click(screen.getByRole('button', { name: 'Create game' }));
}
async function open() {
  renderAt('/games/new');
  await screen.findByLabelText('Race');
}
function posted(api: { requests: RecordedRequest[] }) {
  return api.requests.find((request) => request.method === 'POST');
}

describe('the games list', () => {
  it('has a New game button to the form', async () => {
    mockApi({ ...base, 'GET /api/world/resources?type=game': () => json(200, { items: [] }) });
    renderAt('/games');
    fireEvent.click(await screen.findByRole('link', { name: 'New game' }));
    await waitFor(() => expect(currentLocation()).toBe('/games/new'));
  });
});

describe('the new game form errors', () => {
  it('shows the message of a 400', async () => {
    mockApi({
      ...base,
      'POST /api/world/games': () => json(400, { error: 'race: unknown elf' }),
    });
    await open();
    submit();
    expect(await screen.findByRole('alert')).toHaveTextContent('race: unknown elf');
    expect(currentLocation()).toBe('/games/new');
    expect(screen.getByRole('button', { name: 'Create game' })).toBeEnabled();
  });

  it('says something for a 403', async () => {
    mockApi({ ...base, 'POST /api/world/games': () => json(403, {}) });
    await open();
    submit();
    await waitFor(() => expect(screen.getByRole('alert')).not.toBeEmptyDOMElement());
  });

  it('shows an error when the profiles cannot be loaded', async () => {
    mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'GET /api/world/games/profiles': () => json(500, {}),
    });
    renderAt('/games/new');
    expect(await screen.findByText(/HTTP 500/)).toBeInTheDocument();
  });

  it('says so when the server lists no profile this page knows', async () => {
    mockApi({
      ...base,
      'GET /api/world/games/profiles': () =>
        json(200, { profiles: [{ name: 'labyrinth', options: { size: 3 } }] }),
    });
    renderAt('/games/new');
    expect(await screen.findByText(/cannot make any game this page knows/)).toBeInTheDocument();
  });
});

describe('a new descent', () => {
  it('posts the character chosen', async () => {
    const api = mockApi({
      ...base,
      'POST /api/world/games': () => json(201, MADE),
    });
    renderAt('/games/new');
    expect(await screen.findByLabelText('Race')).toHaveValue('human');
    fireEvent.change(screen.getByLabelText('Race'), { target: { value: 'dwarf' } });
    submit();
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({
      profile: 'descent',
      options: {
        character: { race: 'dwarf', characterClass: 'fighter', background: 'adventurer' },
      },
    });
    expect(posted(api)?.headers.get('Authorization')).toBe('Bearer jwt-alice');
  });

  async function createNamed(name: string, answer: () => Response) {
    const api = mockApi({
      ...base,
      'POST /api/world/games': answer,
    });
    renderAt('/games/new');
    const field = await screen.findByLabelText('Name (optional)');
    await waitFor(() => expect(field).toHaveAttribute('placeholder', 'alice'));
    expect(field).toHaveAttribute('maxlength', '32');
    fireEvent.change(field, { target: { value: name } });
    submit();
    return api;
  }

  it('posts the name given, without the spaces round it', async () => {
    const api = await createNamed('  Zoë the Bold ', () => json(201, MADE));
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toMatchObject({ options: { character: { name: 'Zoë the Bold' } } });
  });

  it('posts no name for one of only spaces: the username is used', async () => {
    const api = await createNamed('   ', () => json(201, MADE));
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({
      profile: 'descent',
      options: { character: character.defaultChoice },
    });
  });

  it("shows the server's reason for refusing a name", async () => {
    const error = 'name: may only have letters';
    await createNamed('<b>', () => json(400, { error }));
    expect(await screen.findByText(error)).toBeInTheDocument();
  });
});
