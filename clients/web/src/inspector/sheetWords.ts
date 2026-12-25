// The words for the keys of a creature's sheet (`docs/actions.md` "Sheet"). A key without any shows as itself.
import type { Attack, Stat, StatEffect, Step } from '../api/sheet.ts';

/** What a step's value is. One that is a skill or an item is called by its name. */
const STEP_WORDS: Record<string, string> = {
  one: 'to start from',
  diminishing: 'diminishing returns',
  'natural-armour': 'hide, scales or skin',
  protection: 'protection of the piece',
  coverage: 'share of the body it covers',
  armour: 'armour',
  blow: 'the blow, in hp',
  taken: 'what gets through',
  size: 'size: the smaller, the harder to hit',
  'reference-radius': 'a human’s radius, in m',
  radius: 'its own radius, in m',
  exponent: 'how strongly it counts',
  shields: 'shields',
  encumbrance: 'the weight it wears',
  load: 'weight for its strength',
  nothing: 'with nothing on',
  immobile: 'can’t move',
  weapon: 'weapon',
  bash: 'any shield',
  'shield-weight': 'weight of the shield',
  'shield-mass': 'weight of the shield',
  'weapon-weight': 'weight of the weapon',
  'weapon-load': 'weight for its strength',
  'weapon-mass': 'mass of the weapon, in kg',
  mean: 'mean damage',
  spread: 'spread of every blow',
  body: 'race and levels',
  'full-rate': 'full rate',
  'not-held-back': 'share the last blow leaves',
  whole: 'nothing left to regain',
  'max-hp': 'max hp',
  'regeneration-share': 'share regained each second',
  attributes: 'strength and dexterity',
  'strength-share': 'share that strength counts for',
  finesse: 'share that dexterity counts for',
  level: 'level',
  'first-level': 'experience the first level takes',
  'next-level': 'next level',
  'level-now': 'level now',
  'to-next': 'experience the whole level takes',
};

const NAMED_WORDS: Record<string, (name: string) => string> = {
  skill: (name) => `${name} skill`,
  'item-mass': (name) => `${name}, in kg`,
};

/** What a stat affects. */
const EFFECT_WORDS: Record<string, string> = {
  accuracy: 'Accuracy',
  'blow-damage': 'Damage of a blow',
  'throw-damage': 'Damage of a throw',
  'throw-range': 'Range of a throw',
  'throw-accuracy': 'Accuracy of a throw',
  'throw-time': 'Time a throw takes',
  'strike-time': 'Time a strike takes',
  evasion: 'Evasion',
  hearing: 'Keenness of hearing',
  'step-noise': 'Loudness of a step',
  regeneration: 'Regeneration’s multiplier',
  'worn-load': 'Weight of what is worn',
  'shield-evasion': 'Evasion from a shield',
  'bash-accuracy': 'Accuracy of a bash',
  'bash-damage': 'Damage of a bash',
  'bash-time': 'Time a bash takes',
  'max-hp': 'Max hp',
};

const LOAD_WORDS: Record<string, string> = {
  worn: 'Worn weight',
  wielded: 'Weapon’s weight',
};

/** A weapon's skill acts only on blows with that kind of weapon. */
const WITH_THE_WEAPON = new Set(['accuracy', 'blow-damage', 'strike-time']);

function plain(key: string): string {
  return key.replaceAll('-', ' ');
}

export function capital(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

export function stepWords({ label, name }: Step): string {
  if (name !== undefined) return NAMED_WORDS[label]?.(name) ?? name;
  return STEP_WORDS[label] ?? plain(label);
}

export function effectWords({ effect }: StatEffect, { kind, stat }: Stat): string {
  const words = EFFECT_WORDS[effect] ?? capital(plain(effect));
  if (kind !== 'skill' || !WITH_THE_WEAPON.has(effect)) return words;
  return stat === 'unarmed' ? `${words}, unarmed` : `${words} with ${stat}`;
}

export function statWords({ stat, kind }: Stat): string {
  if (kind === 'skill') return `${capital(stat)} skill`;
  return LOAD_WORDS[stat] ?? capital(plain(stat));
}

export function attackWords({ action, weapon }: Attack): string {
  return `${capital(action)}: ${weapon ?? 'natural weapon'}`;
}
