import { fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { json, ALICE, mockApi, storeTestSession } from '../test/mockApi.ts';
import type { RecordedRequest } from '../test/mockApi.ts';
import { currentLocation, renderAt } from '../test/renderAt.tsx';

const PROFILES = {
  profiles: [
    {
      name: 'arena',
      options: {
        mobs: [
          { prototype: 'goblin', name: 'goblin', faction: 'goblin' },
          { prototype: 'wild-dog', name: 'wild dog', faction: 'beast' },
        ],
        maxDensPerMob: 4,
      },
    },
    { name: 'dive', options: {} },
    { name: 'orbiter', options: {} },
    { name: 'labyrinth', options: { size: 3 } },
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

function goblins() {
  return screen.getByLabelText(/Dens of goblin/);
}
function dogs() {
  return screen.getByLabelText(/Dens of wild dog/);
}
function submit() {
  return fireEvent.click(screen.getByRole('button', { name: 'Create game' }));
}
async function open() {
  renderAt('/games/new');
  await screen.findByLabelText(/Dens of goblin/);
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

describe('the new game form', () => {
  it('is built from the profile: one count per mob, with its limit', async () => {
    mockApi(base);
    await open();
    expect(goblins()).toHaveValue(1);
    expect(dogs()).toHaveValue(0);
    expect(dogs()).toHaveAttribute('max', '4');
  });

  it('posts the dens, leaves out a mob with count 0 and opens the game', async () => {
    const api = mockApi({ ...base, 'POST /api/world/games': () => json(201, MADE) });
    await open();
    fireEvent.change(goblins(), { target: { value: '2' } });
    submit();
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({
      profile: 'arena',
      options: { dens: [{ prototype: 'goblin', count: 2 }] },
    });
    expect(posted(api)?.headers.get('Authorization')).toBe('Bearer jwt-alice');
  });

  it('sends both mobs when both are chosen', async () => {
    const api = mockApi({ ...base, 'POST /api/world/games': () => json(201, MADE) });
    await open();
    fireEvent.change(dogs(), { target: { value: '1' } });
    submit();
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({
      profile: 'arena',
      options: {
        dens: [
          { prototype: 'goblin', count: 1 },
          { prototype: 'wild-dog', count: 1 },
        ],
      },
    });
  });
});

describe('the new game form errors', () => {
  it('asks for a den when all counts are 0, without a request', async () => {
    const api = mockApi(base);
    await open();
    fireEvent.change(goblins(), { target: { value: '0' } });
    submit();
    expect(await screen.findByRole('alert')).toHaveTextContent('Choose at least one den.');
    expect(posted(api)).toBeUndefined();
  });

  it('rejects a count over the limit', async () => {
    mockApi(base);
    await open();
    fireEvent.change(goblins(), { target: { value: '5' } });
    submit();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'goblin dens must be a whole number from 0 to 4',
    );
  });

  it('shows the message of a 400', async () => {
    mockApi({
      ...base,
      'POST /api/world/games': () => json(400, { error: 'dens: unknown prototype' }),
    });
    await open();
    submit();
    expect(await screen.findByRole('alert')).toHaveTextContent('dens: unknown prototype');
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
});

describe('a new dive or orbiter game', () => {
  it('offers the profiles this page knows, the arena first', async () => {
    mockApi(base);
    await open();
    const kinds = screen.getAllByRole('radio').map((radio) => (radio as HTMLInputElement).value);
    expect(kinds).toEqual(['arena', 'dive', 'orbiter']);
    expect(screen.getByRole('radio', { name: 'Arena' })).toBeChecked();
  });

  it('posts the dive with no options and opens the game', async () => {
    const api = mockApi({ ...base, 'POST /api/world/games': () => json(201, MADE) });
    await open();
    fireEvent.click(screen.getByRole('radio', { name: 'Dive' }));
    expect(screen.queryByLabelText(/Dens of goblin/)).toBeNull();
    expect(screen.getByText(/takes the stairs down level after level/)).toBeInTheDocument();
    submit();
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({ profile: 'dive', options: {} });
  });

  it('posts the orbiter game with no options', async () => {
    const api = mockApi({ ...base, 'POST /api/world/games': () => json(201, MADE) });
    await open();
    fireEvent.click(screen.getByRole('radio', { name: 'Orbiter' }));
    expect(screen.getByText(/throws pebbles at it for 8 game hours/)).toBeInTheDocument();
    submit();
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({ profile: 'orbiter', options: {} });
  });

  it('shows no choice when the server has only one known profile', async () => {
    mockApi({
      'GET /api/auth/me': () => json(200, ALICE),
      'GET /api/world/games/profiles': () => json(200, { profiles: [PROFILES.profiles[1]] }),
    });
    renderAt('/games/new');
    await screen.findByText(/takes the stairs down/);
    expect(screen.queryByRole('radio')).toBeNull();
  });
});

describe('a new descent', () => {
  const character = {
    ...{ races: ['human', 'dwarf'], characterClasses: ['fighter'], backgrounds: ['adventurer'] },
    defaultChoice: { race: 'human', characterClass: 'fighter', background: 'adventurer' },
    maxNameLength: 32,
  };
  const profiles = [...PROFILES.profiles, { name: 'descent', options: { character } }];

  it('is the default, and posts the character chosen', async () => {
    const api = mockApi({
      ...base,
      'GET /api/world/games/profiles': () => json(200, { profiles }),
      'POST /api/world/games': () => json(201, MADE),
    });
    renderAt('/games/new');
    expect(await screen.findByRole('radio', { name: 'Descent' })).toBeChecked();
    expect(screen.getByLabelText('Race')).toHaveValue('human');
    fireEvent.change(screen.getByLabelText('Race'), { target: { value: 'dwarf' } });
    submit();
    await waitFor(() => expect(currentLocation()).toBe(`/games/${GAME_UUID}`));
    expect(posted(api)?.body).toEqual({
      profile: 'descent',
      options: {
        character: { race: 'dwarf', characterClass: 'fighter', background: 'adventurer' },
      },
    });
  });

  async function createNamed(name: string, answer: () => Response) {
    const api = mockApi({
      ...base,
      'GET /api/world/games/profiles': () => json(200, { profiles }),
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
