import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { errorMessage, isAbortError } from '../api/client.ts';
import {
  createGame,
  isKnownProfile,
  listProfiles,
  type ArenaProfile,
  type WatchProfile,
  type KnownProfile,
  type Mob,
} from '../api/games.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { FormError } from '../forms/Field.tsx';
import { gamePath } from '../resources/routeIds.ts';
import { densOf, initialCounts, serverMessage, type Counts } from './newGameForm.ts';

type Profiles = { profiles: KnownProfile[] | null; error: string | null };

function useProfiles(): Profiles {
  const { authRequest } = useAuth();
  const [profiles, setProfiles] = useState<KnownProfile[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    const controller = new AbortController();
    listProfiles(authRequest, controller.signal).then(
      (all) => {
        const known = all.filter(isKnownProfile);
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
  arena: 'Arena',
  dive: 'Dive',
  orbiter: 'Orbiter',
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
  return profile.name === 'arena' ? (
    <ArenaForm profile={profile} />
  ) : (
    <WatchForm profile={profile} />
  );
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

/** Posts the game and opens it; `options` gives what to send, or what is wrong with the form. */
function useSubmit(profile: KnownProfile, options: () => { options: object } | { error: string }) {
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

function CreateButton({ pending }: { pending: boolean }) {
  return (
    <button type="submit" disabled={pending}>
      {pending ? 'Creating…' : 'Create game'}
    </button>
  );
}

const WATCH_ABOUT: Record<WatchProfile['name'], string> = {
  dive:
    'A dive: the diver, played by the server, takes the stairs down level after level until it ' +
    'reaches its last depth, and stops there.',
  orbiter:
    'An orbiter game: one room with a pillar and three mice. The orbiter, played by the server, ' +
    'circles the pillar and throws pebbles at it for 8 game hours, and stops there.',
};

function WatchForm({ profile }: { profile: WatchProfile }) {
  const { message, pending, submit } = useSubmit(profile, () => ({ options: {} }));
  return (
    <form className="auth-form new-game-form" onSubmit={submit} noValidate>
      <p>
        {WATCH_ABOUT[profile.name]} You watch. Abandon the game from its page when you are done.
      </p>
      <FormError message={message} />
      <CreateButton pending={pending} />
    </form>
  );
}

function ArenaForm({ profile }: { profile: ArenaProfile }) {
  const { mobs, maxDensPerMob } = profile.options;
  const [counts, setCounts] = useState<Counts>(() => initialCounts(mobs));
  const { message, pending, submit } = useSubmit(profile, () => {
    const result = densOf(mobs, counts, maxDensPerMob);
    return 'error' in result ? result : { options: { dens: result.dens } };
  });
  return (
    <form className="auth-form new-game-form" onSubmit={submit} noValidate>
      <p>
        An arena: one room, with a den for each mob below. The mobs fight each other; you watch.
        Each den may hold up to {maxDensPerMob} of its mob, and 0 leaves the mob out.
      </p>
      {mobs.map((mob) => (
        <MobField
          key={mob.prototype}
          mob={mob}
          max={maxDensPerMob}
          value={counts[mob.prototype] ?? ''}
          onChange={(value) => setCounts({ ...counts, [mob.prototype]: value })}
        />
      ))}
      <FormError message={message} />
      <CreateButton pending={pending} />
    </form>
  );
}

interface MobFieldProps {
  mob: Mob;
  max: number;
  value: string;
  onChange(value: string): void;
}

function MobField({ mob, max, value, onChange }: MobFieldProps) {
  const id = `dens-${mob.prototype}`;
  return (
    <div className="field">
      <label htmlFor={id}>
        Dens of {mob.name} <span className="field-hint">(faction {mob.faction})</span>
      </label>
      <input
        id={id}
        type="number"
        inputMode="numeric"
        min={0}
        max={max}
        step={1}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </div>
  );
}
