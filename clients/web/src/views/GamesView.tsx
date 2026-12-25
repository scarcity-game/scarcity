import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { errorMessage, isAbortError } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { ListedResource, ResourceBody } from '../resources/cache.ts';
import { gamePath } from '../resources/routeIds.ts';
import { listResources } from '../resources/worldApi.ts';
import { gameStatus, ownerText, statusText } from './gameFacts.ts';

export function resourceName(resource: ResourceBody): string {
  return typeof resource.name === 'string' ? resource.name : resource.id;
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

// One game: its name (to its page), its status, who made it, and its id.
function GameRow({ game, userId }: { game: ListedResource; userId: string | undefined }) {
  const madeBy = ownerText(game, userId);
  return (
    <li>
      <Link to={gamePath(game.id)}>{resourceName(game)}</Link>{' '}
      <span className={`game-status-tag game-status-${gameStatus(game)}`}>{statusText(game)}</span>
      {madeBy && <span className="game-owner"> · {madeBy}</span>} <code>{game.id}</code>
    </li>
  );
}

export function GamesView() {
  const { authRequest, user } = useAuth();
  const [games, setGames] = useState<ListedResource[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    listResources(authRequest, 'game', controller.signal).then(setGames, (err: unknown) => {
      if (!isAbortError(err)) setError(errorMessage(err));
    });
    return () => controller.abort();
  }, [authRequest]);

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
            <GameRow key={game.id} game={game} userId={user?.id} />
          ))}
        </ul>
      )}
    </>
  );
}
