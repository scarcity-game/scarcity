import { useState } from 'react';
import { abandonGame } from '../api/games.ts';
import { worldErrorMessage } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { Resource } from '../resources/cache.ts';

// A game's status (`docs/resources.md`, "Game status"), and its owner's control to abandon it (#572).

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

/** A game without a status is open, as the server reads it. */
export function gameStatus(game: Resource): string {
  return typeof game.status === 'string' ? game.status : 'open';
}

function isPlayable(game: Resource): boolean {
  const status = gameStatus(game);
  return status === 'open' || status === 'idle';
}

function statusText(game: Resource): string {
  const label = STATUS_LABELS[gameStatus(game)] ?? gameStatus(game);
  const because = typeof game.closedBecause === 'string' ? game.closedBecause : null;
  if (because === null) return label;
  return `${label}: ${CLOSED_BECAUSE[because] ?? because}`;
}

interface Abandon {
  confirming: boolean;
  busy: boolean;
  error: string | null;
  ask: () => void;
  cancel: () => void;
  confirm: () => void;
}

function useAbandon(gameId: string, onAbandoned: (game: Resource) => void): Abandon {
  const { authRequest } = useAuth();
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const confirm = () => {
    setBusy(true);
    setError(null);
    abandonGame(authRequest, gameId).then(
      (game) => {
        setBusy(false);
        setConfirming(false);
        onAbandoned(game);
      },
      (err: unknown) => {
        setBusy(false);
        setError(worldErrorMessage(err));
      },
    );
  };
  return {
    confirming,
    busy,
    error,
    ask: () => setConfirming(true),
    cancel: () => setConfirming(false),
    confirm,
  };
}

function AbandonConfirm({ abandon }: { abandon: Abandon }) {
  return (
    <div className="abandon-confirm" role="group" aria-label="Abandon this game">
      <p>Abandon this game? It can still be watched, but nobody can play it again.</p>
      <button type="button" className="danger" disabled={abandon.busy} onClick={abandon.confirm}>
        {abandon.busy ? 'Abandoning…' : 'Abandon'}
      </button>{' '}
      <button type="button" disabled={abandon.busy} onClick={abandon.cancel}>
        Cancel
      </button>
    </div>
  );
}

function AbandonControl({
  game,
  onAbandoned,
}: {
  game: Resource;
  onAbandoned: (game: Resource) => void;
}) {
  const abandon = useAbandon(game.id, onAbandoned);
  return (
    <>
      {abandon.confirming ? (
        <AbandonConfirm abandon={abandon} />
      ) : (
        <button type="button" onClick={abandon.ask}>
          Abandon game
        </button>
      )}
      {abandon.error && (
        <p className="form-error" role="alert">
          {abandon.error}
        </p>
      )}
    </>
  );
}

/** The game's status; for its owner, while it can be played, the control to abandon it. */
export function GameStatusPanel({
  game,
  onAbandoned,
}: {
  game: Resource;
  onAbandoned: (game: Resource) => void;
}) {
  const { user } = useAuth();
  const owned = user !== null && game.owner === user.id;
  return (
    <section className="game-status" aria-label="Game status">
      <p>
        Status: <strong>{statusText(game)}</strong>
        {owned && <span className="game-owner"> · You made this game</span>}
      </p>
      {owned && isPlayable(game) && <AbandonControl game={game} onAbandoned={onAbandoned} />}
    </section>
  );
}
