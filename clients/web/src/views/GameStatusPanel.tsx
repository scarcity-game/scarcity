import { useState } from 'react';
import { Link } from 'react-router';
import { abandonGame } from '../api/games.ts';
import { worldErrorMessage } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { Resource } from '../resources/cache.ts';
import { isPlayable, ownedBy, ownerText, statusText } from './gameFacts.ts';

// A game's status (`docs/games.md`, "Game status"), its owner, and the owner's control to abandon it (#572).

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
  function confirm() {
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
  }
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

/** To where the one who plays it is; it keeps its place while they are between areas. */
function Enter({ to }: { to: string | null }) {
  if (to === null)
    return (
      <button type="button" className="enter-game" disabled>
        Enter
      </button>
    );
  return (
    <Link className="button-link enter-game" to={to}>
      Enter
    </Link>
  );
}

interface GameStatusPanelProps {
  game: Resource;
  /** The path of the area where it is played now. */
  enter: string | null;
  onAbandoned: (game: Resource) => void;
}

/** The game's status; while it can be played, the way in, and for its owner the control to abandon it. */
export function GameStatusPanel({ game, enter, onAbandoned }: GameStatusPanelProps) {
  const { user } = useAuth();
  const madeBy = ownerText(game, user?.id);
  return (
    <section className="game-status" aria-label="Game status">
      <p>
        Status: <strong>{statusText(game)}</strong>
        {madeBy && <span className="game-owner"> · {madeBy}</span>}
      </p>
      {isPlayable(game) && (
        <>
          <Enter to={enter} />{' '}
          {ownedBy(game, user?.id) && <AbandonControl game={game} onAbandoned={onAbandoned} />}
        </>
      )}
    </section>
  );
}
