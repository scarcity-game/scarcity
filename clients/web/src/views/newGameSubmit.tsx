import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { errorMessage, isApiError } from '../api/client.ts';
import { createGame, type DescentProfile } from '../api/games.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { gamePath } from '../resources/routeIds.ts';

/** The server's `{"error"}` message of a 400, else undefined. */
function serverMessage(err: unknown): string | undefined {
  return isApiError(err) && err.status === 400 ? err.worldError : undefined;
}

/** Posts the game and opens it; `options` gives what to send. */
export function useSubmit(profile: DescentProfile, options: () => object) {
  const { authRequest } = useAuth();
  const navigate = useNavigate();
  const [message, setMessage] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setMessage(null);
    setPending(true);
    try {
      const made = await createGame(authRequest, profile.name, options());
      void navigate(gamePath(made.game));
    } catch (err) {
      setMessage(serverMessage(err) ?? errorMessage(err));
      setPending(false);
    }
  }
  return { message, pending, submit };
}

export function CreateButton({ pending }: { pending: boolean }) {
  return (
    <button type="submit" disabled={pending}>
      {pending ? 'Creating…' : 'Create game'}
    </button>
  );
}
