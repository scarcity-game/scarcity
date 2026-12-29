// What the games list and a game's page say about a game (`docs/games.md`, "Game status"): its status, why it
// closed, and who made it.
import type { ResourceBody } from '../resources/cache.ts';
import { field } from '../resources/fields.ts';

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

/** A game, or an event of one, that may say its status. */
type HasStatus = Readonly<Record<string, unknown>>;

/** A game without a status is open, as the server reads it. */
export function gameStatus(game: HasStatus): string {
  return typeof game.status === 'string' ? game.status : 'open';
}

export function isPlayable(game: ResourceBody): boolean {
  const status = gameStatus(game);
  return status === 'open' || status === 'idle';
}

/** "Open", or "Closed: abandoned by its owner". */
export function statusText(game: HasStatus): string {
  const label = STATUS_LABELS[gameStatus(game)] ?? gameStatus(game);
  const because = typeof game.closedBecause === 'string' ? game.closedBecause : null;
  if (because === null) return label;
  return `${label}: ${CLOSED_BECAUSE[because] ?? because}`;
}

/** How a game its character won, or whose death ended it, went (`docs/games.md`, "Games", `result`). */
export interface GameResult {
  character: string;
  race: string;
  characterClass?: string;
  background?: string;
  /** The deepest area reached: 0 is the first floor. */
  depth: number;
  level: number;
  kills: number;
  killedBy?: { prototype: string; name: string };
  time: number;
}

/** What the character was made of: "human fighter". */
export function madeText({ race, characterClass }: GameResult): string {
  return [race, characterClass].filter(Boolean).join(' ');
}

export function killerText({ killedBy }: GameResult): string {
  return killedBy?.name ?? 'unknown';
}

function isResult(value: unknown): value is GameResult {
  const numbers = ['depth', 'level', 'kills', 'time'];
  return (
    typeof field(value, 'character') === 'string' &&
    typeof field(value, 'race') === 'string' &&
    numbers.every((key) => typeof field(value, key) === 'number')
  );
}

/** A game that a win or a death ended. */
export type EndedGame = GameResult & { won: boolean };

/** How the game went, and whether it was won; null while it is played, or when it ended another way. */
export function gameResult(game: ResourceBody): EndedGame | null {
  return isResult(game.result) ? { ...game.result, won: game.closedBecause === 'won' } : null;
}

function isOwner(value: unknown): value is Owner {
  if (typeof value !== 'object' || value === null) return false;
  const { sub, username } = value as Record<string, unknown>;
  return typeof sub === 'string' && typeof username === 'string';
}

/** The wall time the game ended; null while it is played. */
export function endedAt(game: ResourceBody): string | null {
  return !isPlayable(game) && typeof game.statusAt === 'string' ? game.statusAt : null;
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
