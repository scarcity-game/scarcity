// New games (`docs/resources.md`, "New games"): the profiles a game can be made from, and making one.
import type { Resource } from '../resources/cache.ts';
import type { Request } from '../resources/worldApi.ts';

export interface Mob {
  prototype: string;
  name: string;
  faction: string;
}

export interface ArenaOptions {
  mobs: Mob[];
  maxDensPerMob: number;
}

/** A profile as the server lists it; the form knows `descent`, `arena`, `dive` and `orbiter` and leaves out any other. */
export interface Profile {
  name: string;
  options: unknown;
}

export interface ArenaProfile extends Profile {
  name: 'arena';
  options: ArenaOptions;
}

/** The races, classes and backgrounds a character may be made of, by name. */
export interface CharacterOptions {
  races: string[];
  characterClasses: string[];
  backgrounds: string[];
  defaultChoice: CharacterChoice;
  /** The most characters a name of the user's own may have. */
  maxNameLength: number;
}

export interface CharacterChoice {
  race: string;
  characterClass: string;
  background: string;
  /** The character's name; absent: the username. */
  name?: string;
}

/** A descent (#1508), the default game: the user's character goes down floor by floor until it dies. */
export interface DescentProfile extends Profile {
  name: 'descent';
  options: { character: CharacterOptions };
}

/** A dive (#504): the diver npc goes down level after level; it has no options. */
export interface DiveProfile extends Profile {
  name: 'dive';
  options: Record<string, never>;
}

/** An orbiter game (#576): the test room, its orbiter played until 8 game hours; it has no options. */
export interface OrbiterProfile extends Profile {
  name: 'orbiter';
  options: Record<string, never>;
}

/** A profile with no options: the server plays it, and its owner watches. */
export type WatchProfile = DiveProfile | OrbiterProfile;

export type KnownProfile = DescentProfile | ArenaProfile | WatchProfile;

const KNOWN: ReadonlySet<string> = new Set<KnownProfile['name']>([
  'descent',
  'arena',
  'dive',
  'orbiter',
]);

export function isKnownProfile(profile: Profile): profile is KnownProfile {
  return KNOWN.has(profile.name);
}

export interface Den {
  prototype: string;
  count: number;
}

export interface NewGame {
  game: string;
  area: string;
  entity: string;
}

export async function listProfiles(request: Request, signal?: AbortSignal): Promise<Profile[]> {
  const body = await request<{ profiles: Profile[] }>('/api/world/games/profiles', { signal });
  return body.profiles;
}

export function createGame(request: Request, profile: string, options: object): Promise<NewGame> {
  return request<NewGame>('/api/world/games', { method: 'POST', body: { profile, options } });
}

/** The owner gives the game up (`docs/resources.md`, "Game status"): the answer is the game, now closed. */
export function abandonGame(request: Request, gameId: string): Promise<Resource> {
  return request<Resource>(`/api/world/games/${encodeURIComponent(gameId)}/abandon`, {
    method: 'POST',
  });
}
