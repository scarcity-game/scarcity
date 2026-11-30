// What the games list and a game's page say about a game (`docs/resources.md`, "Game status"): its status, why it
// closed, and who made it.
import type { ResourceBody } from '../resources/cache.ts';

const STATUS_LABELS: Record<string, string> = {
  open: 'Open',
  idle: 'Idle',
  closed: 'Closed',
  archived: 'Archived',
};

const CLOSED_BECAUSE: Record<string, string> = {
  abandoned: 'abandoned by its owner',
  won: 'won',
  died: 'everyone in it died',
  idle: 'nobody played it for 30 days',
};

/** A game's owner: the user who made it, by their id and their name then. */
export interface Owner {
  sub: string;
  username: string;
}

/** A game without a status is open, as the server reads it. */
export function gameStatus(game: ResourceBody): string {
  return typeof game.status === 'string' ? game.status : 'open';
}

export function isPlayable(game: ResourceBody): boolean {
  const status = gameStatus(game);
  return status === 'open' || status === 'idle';
}

/** "Open", or "Closed: abandoned by its owner". */
export function statusText(game: ResourceBody): string {
  const label = STATUS_LABELS[gameStatus(game)] ?? gameStatus(game);
  const because = typeof game.closedBecause === 'string' ? game.closedBecause : null;
  if (because === null) return label;
  return `${label}: ${CLOSED_BECAUSE[because] ?? because}`;
}

function isOwner(value: unknown): value is Owner {
  if (typeof value !== 'object' || value === null) return false;
  const { sub, username } = value as Record<string, unknown>;
  return typeof sub === 'string' && typeof username === 'string';
}

/** The game's owner; null for a game a seeder or a service made. */
export function gameOwner(game: ResourceBody): Owner | null {
  return isOwner(game.owner) ? game.owner : null;
}

export function ownedBy(game: ResourceBody, userId: string | undefined): boolean {
  return userId !== undefined && gameOwner(game)?.sub === userId;
}

/** "Made by you", "Made by alice", or null when nobody owns it. */
export function ownerText(game: ResourceBody, userId: string | undefined): string | null {
  const owner = gameOwner(game);
  if (owner === null) return null;
  return owner.sub === userId ? 'Made by you' : `Made by ${owner.username}`;
}
