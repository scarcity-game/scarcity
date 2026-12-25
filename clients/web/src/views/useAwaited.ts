import { useAuth } from '../auth/AuthProvider.tsx';
import type { OwnEntity } from '../game/turn.ts';
import type { Resource } from '../resources/cache.ts';
import { isPlayable, ownedBy } from './gameFacts.ts';

/** Whether the user plays `game`: they made it, though their character may be between two areas and so in none. */
export function isPlayedBy(game: Resource | null | undefined, userId: string | undefined): boolean {
  return !!game && isPlayable(game) && ownedBy(game, userId);
}

/**
 * What the user waits on in `area` while it isn't their turn (`useStuckTurn`): a new key for each change of the area.
 * Null on their own turn, with no area, and for someone who only watches.
 */
export function useAwaited(
  area: Resource | undefined,
  own: OwnEntity | null,
  game: Resource | undefined,
): string | null {
  const { user } = useAuth();
  const waits = own === null ? isPlayedBy(game, user?.id) : !own.myTurn;
  return area !== undefined && waits ? `${area.id} ${area.version}` : null;
}
