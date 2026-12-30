import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { errorMessage, isAbortError } from '../api/client.ts';
import { isKnownProfile, listProfiles, type DiveProfile, type KnownProfile } from '../api/games.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { FormError } from '../forms/Field.tsx';
import { DescentForm } from './DescentForm.tsx';
import { CreateButton, useSubmit } from './newGameSubmit.tsx';

type Profiles = { profiles: KnownProfile[] | null; error: string | null };

/** The descent is the default game, so it comes first; the rest as the server lists them. */
function descentFirst(profiles: KnownProfile[]): KnownProfile[] {
  const descent = profiles.filter((profile) => profile.name === 'descent');
  return [...descent, ...profiles.filter((profile) => profile.name !== 'descent')];
}

function useProfiles(): Profiles {
  const { authRequest } = useAuth();
  const [profiles, setProfiles] = useState<KnownProfile[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    const controller = new AbortController();
    listProfiles(authRequest, controller.signal).then(
      (all) => {
        const known = descentFirst(all.filter(isKnownProfile));
        if (known.length > 0) setProfiles(known);
        else setError('This server cannot make any game this page knows.');
      },
      (err: unknown) => {
        if (!isAbortError(err)) setError(errorMessage(err));
      },
    );
    return () => controller.abort();
  }, [authRequest]);
  return { profiles, error };
}

const KIND_LABELS: Record<KnownProfile['name'], string> = {
  descent: 'Descent',
  dive: 'Dive',
};

function KindChoice(props: {
  profiles: KnownProfile[];
  chosen: string;
  onChoose(name: string): void;
}) {
  return (
    <fieldset className="game-kind">
      <legend>Kind of game</legend>
      {props.profiles.map((profile) => (
        <label key={profile.name}>
          <input
            type="radio"
            name="kind"
            value={profile.name}
            checked={props.chosen === profile.name}
            onChange={() => props.onChoose(profile.name)}
          />{' '}
          {KIND_LABELS[profile.name]}
        </label>
      ))}
    </fieldset>
  );
}

function ProfileForm({ profile }: { profile: KnownProfile }) {
  switch (profile.name) {
    case 'descent':
      return <DescentForm profile={profile} />;
    case 'dive':
      return <DiveForm profile={profile} />;
  }
}

function Forms({ profiles, first }: { profiles: KnownProfile[]; first: KnownProfile }) {
  const [chosen, setChosen] = useState<string>(first.name);
  const profile = profiles.find((candidate) => candidate.name === chosen) ?? first;
  return (
    <>
      {profiles.length > 1 && (
        <KindChoice profiles={profiles} chosen={profile.name} onChoose={setChosen} />
      )}
      <ProfileForm key={profile.name} profile={profile} />
    </>
  );
}

export function NewGameView() {
  const { profiles, error } = useProfiles();
  return (
    <>
      <h1>New game</h1>
      {error && <p className="form-error">{error}</p>}
      {!error && profiles === null && <p>Loading…</p>}
      {profiles?.[0] && <Forms profiles={profiles} first={profiles[0]} />}
      <p>
        <Link to="/games">Back to games</Link>
      </p>
    </>
  );
}

function DiveForm({ profile }: { profile: DiveProfile }) {
  const { message, pending, submit } = useSubmit(profile, () => ({}));
  return (
    <form className="auth-form" onSubmit={submit} noValidate>
      <p>
        A dive: the diver, played by the server, takes the stairs down level after level until it
        reaches its last depth, and stops there. You watch. Abandon the game from its page when you
        are done.
      </p>
      <FormError message={message} />
      <CreateButton pending={pending} />
    </form>
  );
}
