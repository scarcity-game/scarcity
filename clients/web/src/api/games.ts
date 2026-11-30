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

/** A profile as the server lists it; the form knows `arena` and `dive` and leaves out any other. */
export interface Profile {
  name: string;
  options: unknown;
}

export interface ArenaProfile extends Profile {
  name: 'arena';
  options: ArenaOptions;
}

/** A dive (#504): the diver npc goes down level after level; it has no options. */
export interface DiveProfile extends Profile {
  name: 'dive';
  options: Record<string, never>;
}

export type KnownProfile = ArenaProfile | DiveProfile;

export function isKnownProfile(profile: Profile): profile is KnownProfile {
  return profile.name === 'arena' || profile.name === 'dive';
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
