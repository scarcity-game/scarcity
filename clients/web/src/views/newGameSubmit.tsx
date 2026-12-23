import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { errorMessage } from '../api/client.ts';
import { createGame, type KnownProfile } from '../api/games.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { gamePath } from '../resources/routeIds.ts';
import { serverMessage } from './newGameForm.ts';

/** Posts the game and opens it; `options` gives what to send, or what is wrong with the form. */
export function useSubmit(
  profile: KnownProfile,
  options: () => { options: object } | { error: string },
) {
  const { authRequest } = useAuth();
  const navigate = useNavigate();
  const [message, setMessage] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const result = options();
    if ('error' in result) return setMessage(result.error);
    setMessage(null);
    setPending(true);
    try {
      const made = await createGame(authRequest, profile.name, result.options);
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
