import { useEffect, useState } from 'react';
import { Link, Navigate, useParams } from 'react-router';
import { errorMessage, isAbortError } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { StuckTurnNotice } from '../game/StuckTurnNotice.tsx';
import type { ListedResource, Resource } from '../resources/cache.ts';
import { getResource } from '../resources/worldApi.ts';
import { findFollowedArea } from '../resources/followedArea.ts';
import { areaPath, segmentToId } from '../resources/routeIds.ts';
import { AreaListPanel } from './AreaListPanel.tsx';
import { GameRecordPanel } from './GameRecordPanel.tsx';
import { GameResultPanel } from './GameResultPanel.tsx';
import { GameStatusPanel } from './GameStatusPanel.tsx';
import { endedAt, gameResult, gameStatus, isPlayable } from './gameFacts.ts';
import { resourceName } from '../resources/resourceName.ts';
import { NotFoundView } from './NotFoundView.tsx';
import { isPlayedBy } from './useAwaited.ts';

const FOLLOW_RETRY_MS = 2000;

export function GameView() {
  const gameId = segmentToId('game', useParams().gameId);
  return gameId === null ? <NotFoundView /> : <GameLoaded gameId={gameId} />;
}

interface GameAreas {
  game: Resource | null;
  setGame: (game: Resource) => void;
  error: string | null;
  followed: ListedResource | null;
}

type SetError = (message: string) => void;

function useLoadedGame(gameId: string, setError: SetError) {
  const { authRequest } = useAuth();
  const [game, setGame] = useState<Resource | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    function fail(err: unknown) {
      if (!isAbortError(err)) setError(errorMessage(err));
    }
    getResource(authRequest, gameId, { signal: controller.signal }).then(
      (loaded) => setGame(loaded ?? null),
      fail,
    );
    return () => controller.abort();
  }, [authRequest, gameId, setError]);

  return [game, setGame] as const;
}

// With several areas, go where the game's player (or npc) is. It may be between areas
// (arriving by stairs), so look again until it is found.
type Followed = ListedResource | null;
function useFollowedArea(gameId: string, areaCount: number | null, setError: SetError): Followed {
  const { authRequest } = useAuth();
  const [followed, setFollowed] = useState<Followed>(null);

  useEffect(() => {
    if (areaCount === null || areaCount < 2) return;
    const controller = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    function look() {
      findFollowedArea(authRequest, gameId, controller.signal).then(
        (area) => {
          if (controller.signal.aborted) return;
          if (area) setFollowed(area);
          else timer = setTimeout(look, FOLLOW_RETRY_MS);
        },
        (err) => {
          if (!isAbortError(err)) setError(errorMessage(err));
        },
      );
    }
    look();
    return () => {
      controller.abort();
      clearTimeout(timer);
    };
  }, [authRequest, gameId, areaCount, setError]);

  return followed;
}

function useGameAreas(gameId: string): GameAreas {
  const [error, setError] = useState<string | null>(null);
  const [game, setGame] = useLoadedGame(gameId, setError);
  const playable = game !== null && isPlayable(game);
  const followed = useFollowedArea(gameId, playable ? game.children.length : null, setError);
  return { game, setGame, error, followed };
}

/** The player's character may be on its way to an area where a turn is stuck, and arrives in none until it is taken. */
function Looking({ game }: { game: Resource }) {
  const { user } = useAuth();
  return (
    <>
      <p>Looking for the area where the player or npc is…</p>
      <StuckTurnNotice gameId={game.id} waiting={isPlayedBy(game, user?.id) ? game.id : null} />
    </>
  );
}

// With several areas the list shows while the followed one is looked for (nobody is, in a game that is over); with one there is
// nothing to look for, and going straight to it would make "Back to game" bounce back.
function AreaList({ game }: { game: Resource }) {
  const looking = looksForPlayer(game);
  return (
    <>
      {looking && <Looking game={game} />}
      {!isPlayable(game) && <p>Open an area to look around it and read its log.</p>}
      <AreaListPanel gameId={game.id} defaultFilter={looking ? 'active' : 'all'} />
    </>
  );
}

/** Whether the page is about to go to the player's area: there are several, and someone still plays. */
function looksForPlayer(game: Resource): boolean {
  return isPlayable(game) && game.children.length > 1;
}

function NoAreas({ game }: { game: Resource }) {
  if (gameStatus(game) !== 'archived') return <p>This game has no areas.</p>;
  return <p>This game is archived: its areas and their log have been deleted.</p>;
}

// The game's own `children` are its areas (a GET by id lists them).
function AreaStatus({ game, error }: { game: Resource | null; error: string | null }) {
  return (
    <>
      {error && <p className="form-error">{error}</p>}
      {!error && game === null && <p>Loading areas…</p>}
      {game?.children.length === 0 && <NoAreas game={game} />}
      {game && game.children.length > 0 && <AreaList game={game} />}
    </>
  );
}

function GameLoaded({ gameId }: { gameId: string }) {
  const { game, setGame, error, followed } = useGameAreas(gameId);

  const result = game && gameResult(game);
  if (followed) return <Navigate to={areaPath(gameId, followed.id)} replace />;

  return (
    <>
      <h1>{game ? resourceName(game) : 'Game'}</h1>
      <p>
        <Link to="/games">All games</Link>
      </p>
      {game && <GameStatusPanel game={game} onAbandoned={setGame} />}
      {result && <GameResultPanel result={result} at={endedAt(game)} />}
      {game && <GameRecordPanel gameId={game.id} version={game.version} />}
      <AreaStatus game={game} error={error} />
    </>
  );
}
