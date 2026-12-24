import { useState } from 'react';
import type { CharacterChoice, CharacterOptions, DescentProfile } from '../api/games.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { FormError } from '../forms/Field.tsx';
import { CreateButton, useSubmit } from './newGameSubmit.tsx';

function PartSelect(props: {
  label: string;
  names: string[];
  value: string;
  onChange: (name: string) => void;
}) {
  return (
    <label className="field">
      {props.label}
      <select value={props.value} onChange={(event) => props.onChange(event.target.value)}>
        {props.names.map((name) => (
          <option key={name} value={name}>
            {name}
          </option>
        ))}
      </select>
    </label>
  );
}

/** The character's name: optional, the username when left empty. */
function NameField(props: { value: string; maxLength: number; onChange: (name: string) => void }) {
  const { user } = useAuth();
  return (
    <label className="field">
      Name (optional)
      <input
        type="text"
        value={props.value}
        maxLength={props.maxLength}
        placeholder={user?.username}
        autoComplete="off"
        spellCheck={false}
        onChange={(event) => props.onChange(event.target.value)}
      />
    </label>
  );
}

/** What the character is made of: a race, a class and a background, each from the server's list. */
function CharacterFields(props: {
  options: CharacterOptions;
  choice: CharacterChoice;
  onChange: (choice: CharacterChoice) => void;
}) {
  const { options, choice, onChange } = props;
  return (
    <>
      <PartSelect
        label="Race"
        names={options.races}
        value={choice.race}
        onChange={(race) => onChange({ ...choice, race })}
      />
      <PartSelect
        label="Class"
        names={options.characterClasses}
        value={choice.characterClass}
        onChange={(characterClass) => onChange({ ...choice, characterClass })}
      />
      <PartSelect
        label="Background"
        names={options.backgrounds}
        value={choice.background}
        onChange={(background) => onChange({ ...choice, background })}
      />
    </>
  );
}

export function DescentForm({ profile }: { profile: DescentProfile }) {
  const { character } = profile.options;
  const [choice, setChoice] = useState(character.defaultChoice);
  const [name, setName] = useState('');
  const { message, pending, submit } = useSubmit(profile, () => {
    const chosen = name.trim();
    return { options: { character: chosen === '' ? choice : { ...choice, name: chosen } } };
  });
  return (
    <form className="auth-form new-game-form" onSubmit={submit} noValidate>
      <p>
        Your character goes down floor by floor, each more dangerous than the last. Death is for
        good: it ends the game.
      </p>
      <NameField value={name} maxLength={character.maxNameLength} onChange={setName} />
      <CharacterFields options={character} choice={choice} onChange={setChoice} />
      <FormError message={message} />
      <CreateButton pending={pending} />
    </form>
  );
}
