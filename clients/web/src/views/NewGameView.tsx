import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { errorMessage, isAbortError } from '../api/client.ts';
import { isDescent, listProfiles, type DescentProfile } from '../api/games.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { DescentForm } from './DescentForm.tsx';

type Loaded = { descent: DescentProfile | null; error: string | null };

function useDescentProfile(): Loaded {
  const { authRequest } = useAuth();
  const [descent, setDescent] = useState<DescentProfile | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    const controller = new AbortController();
    listProfiles(authRequest, controller.signal).then(
      (all) => {
        const found = all.find(isDescent);
        if (found) setDescent(found);
        else setError('This server cannot make any game this page knows.');
      },
      (err: unknown) => {
        if (!isAbortError(err)) setError(errorMessage(err));
      },
    );
    return () => controller.abort();
  }, [authRequest]);
  return { descent, error };
}

export function NewGameView() {
  const { descent, error } = useDescentProfile();
  return (
    <>
      <h1>New game</h1>
      {error && <p className="form-error">{error}</p>}
      {!error && descent === null && <p>Loading…</p>}
      {descent && <DescentForm profile={descent} />}
      <p>
        <Link to="/games">Back to games</Link>
      </p>
    </>
  );
}
