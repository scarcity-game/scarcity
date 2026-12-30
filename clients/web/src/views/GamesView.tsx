import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { listTotals, type Totals } from '../api/aggregates.ts';
import { errorMessage, isAbortError } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { ListedResource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';
import { gamePath } from '../resources/routeIds.ts';
import { listResources } from '../resources/worldApi.ts';
import { totalsText } from './aggregateWords.ts';
import { gameStatus, ownedBy, ownerText, statusText } from './gameFacts.ts';

function split<T>(all: readonly T[], isFirst: (each: T) => boolean): [T[], T[]] {
  return [all.filter((each) => isFirst(each)), all.filter((each) => !isFirst(each))];
}

function NewGameLink() {
  return (
    <p>
      <Link className="button-link" to="/games/new">
        New game
      </Link>
    </p>
  );
}

// One game: its name (to its page), its status, who made it, what was done in it, and its id.
interface GameRowProps {
  game: ListedResource;
  userId: string | undefined;
  totals: Totals | undefined;
}

function GameRow({ game, userId, totals }: GameRowProps) {
  const madeBy = ownerText(game, userId);
  return (
    <li>
      <Link to={gamePath(game.id)}>{resourceName(game)}</Link>{' '}
      <span className={`game-status-tag game-status-${gameStatus(game)}`}>{statusText(game)}</span>
      {madeBy && <span className="game-owner"> · {madeBy}</span>}
      {totals && <span className="game-owner"> · {totalsText(totals)}</span>} <code>{game.id}</code>
    </li>
  );
}

/** The games, and their totals once those are here too. */
function useGames() {
  const { authRequest } = useAuth();
  const [games, setGames] = useState<ListedResource[] | null>(null);
  const [totals, setTotals] = useState<ReadonlyMap<string, Totals>>(new Map());
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    async function load() {
      const listed = await listResources(authRequest, 'game', signal);
      setGames(listed);
      const ids = listed.map((game) => game.id);
      setTotals(await listTotals(authRequest, ids, signal));
    }
    load().catch((err: unknown) => {
      if (!isAbortError(err)) setError(errorMessage(err));
    });
    return () => controller.abort();
  }, [authRequest]);

  return { games, totals, error };
}

interface GameListProps {
  games: readonly ListedResource[];
  userId: string | undefined;
  totals: ReadonlyMap<string, Totals>;
}

/** The user's own games first, else in the order given. */
function GameList({ games, userId, totals }: GameListProps) {
  const [own, others] = split(games, (game) => ownedBy(game, userId));
  return (
    <ul className="resource-list">
      {[...own, ...others].map((game) => (
        <GameRow key={game.id} {...{ game, userId }} totals={totals.get(game.id)} />
      ))}
    </ul>
  );
}

/** The games being played, and the others folded away. An idle one of the user's own can be taken up again. */
function Games({ games, ...rest }: GameListProps) {
  if (games.length === 0) return <p>There are no games yet.</p>;
  const [active, inactive] = split(games, (game) => {
    const status = gameStatus(game);
    return status === 'open' || (status === 'idle' && ownedBy(game, rest.userId));
  });
  return (
    <>
      {active.length > 0 ? (
        <GameList games={active} {...rest} />
      ) : (
        <p>No game is being played now.</p>
      )}
      {inactive.length > 0 && (
        <details>
          <summary>Inactive games ({inactive.length})</summary>
          <GameList games={inactive} {...rest} />
        </details>
      )}
    </>
  );
}

export function GamesView() {
  const { user } = useAuth();
  const { games, totals, error } = useGames();

  return (
    <>
      <h1>Games</h1>
      <NewGameLink />
      {error && <p className="form-error">{error}</p>}
      {!error && games === null && <p>Loading games…</p>}
      {games && <Games {...{ games, totals }} userId={user?.id} />}
    </>
  );
}
