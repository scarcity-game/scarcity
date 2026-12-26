import { isRemembered, type Resource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';
import { useStuckTurn } from './useStuckTurn.ts';

interface Props {
  gameId: string;
  /** What the user waits on, null for nothing (`useStuckTurn`). */
  waiting: string | null;
  view?: ReadonlyMap<string, Resource>;
}

/** Tells the player that a bug stopped the game: shown while the server says so. */
export function StuckTurnNotice({ gameId, waiting, view }: Props) {
  const turn = useStuckTurn(gameId, waiting);
  if (turn === null) return null;
  const entity = turn.entity === undefined ? undefined : view?.get(turn.entity);
  const who = entity && !isRemembered(entity) ? `the ${resourceName(entity)}` : 'a creature';
  return (
    <p className="stuck-turn" role="alert">
      <strong>You found a bug:</strong> {who} can&apos;t take its turn. The game is stuck; we have
      been told.
    </p>
  );
}
