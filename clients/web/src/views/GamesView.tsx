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
import { gameStatus, ownerText, statusText } from './gameFacts.ts';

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

export function GamesView() {
  const { user } = useAuth();
  const { games, totals, error } = useGames();

  return (
    <>
      <h1>Games</h1>
      <NewGameLink />
      {error && <p className="form-error">{error}</p>}
      {!error && games === null && <p>Loading games…</p>}
      {games?.length === 0 && <p>There are no games yet.</p>}
      {games && games.length > 0 && (
        <ul className="resource-list">
          {games.map((game) => (
            <GameRow key={game.id} game={game} userId={user?.id} totals={totals.get(game.id)} />
          ))}
        </ul>
      )}
    </>
  );
}
