// The words for the keys of a creature's sheet (`docs/actions.md` "Sheet"). A key without any shows as itself.
import type { Source, Stat, StatEffect, Step } from '../api/sheet.ts';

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
  'damage-above': 'luck above the likeliest damage',
  'damage-below': 'luck below the likeliest damage',
  body: 'race and levels',
  'max-hp': 'max hp',
  'regeneration-share': 'share of it each second',
  'share-of-max-hp': 'a share of max hp',
  attributes: 'strength and dexterity',
  might: 'the prize it holds',
  'strength-share': 'share that strength counts for',
  finesse: 'share that dexterity counts for',
  level: 'level',
  'level-growth': 'growth for each level',
  'kills-per-level': 'kills of an equal',
  youth: 'how much sooner a low level comes',
  'next-level': 'next level',
  'level-now': 'level now',
  'to-next': 'experience the whole level takes',
  always: 'the same for everyone',
  speed: 'speed, in m/s',
  'longest-duration': 'the longest step, in s',
  'usual-step': 'a step of someone of 70 kg',
  'body-weight': 'its own weight',
  mass: 'mass, in g',
  'usual-mass': 'the usual mass, in g',
  'one-kilogram': 'an item of 1 kg',
  'item-weight': 'weight of the item',
  hit: 'a hit',
  miss: 'share of it a miss makes',
};

const NAMED_WORDS: Record<string, (name: string) => string> = {
  skill: (name) => `${name} skill`,
  'timed-effect': (name) => `${name.replaceAll('-', ' ')}, for a while`,
  enchantment: (name) => `${name.replaceAll('-', ' ')}, from what it wears`,
  'damage-type': (name) => `${name}, the loudest of its types`,
  'item-mass': (name) => `${name}, in kg`,
};

/** What a stat affects. */
const EFFECT_WORDS: Record<string, string> = {
  accuracy: 'accuracy',
  'blow-damage': 'damage of a blow',
  'blow-damage-below': 'spread of a blow below its likeliest damage',
  'blow-damage-above': 'spread of a blow above its likeliest damage',
  'throw-damage': 'damage of a throw',
  'throw-damage-below': 'spread of a throw below its likeliest damage',
  'throw-damage-above': 'spread of a throw above its likeliest damage',
  'throw-range': 'range of a throw',
  'throw-accuracy': 'accuracy of a throw',
  'throw-time': 'time a throw takes',
  'strike-time': 'time a strike takes',
  evasion: 'evasion',
  hearing: 'keenness of hearing',
  'step-noise': 'loudness of a step',
  regeneration: 'regeneration',
  'worn-load': 'weight of what is worn',
  'shield-evasion': 'evasion from a shield',
  'bash-accuracy': 'accuracy of a bash',
  'bash-damage': 'damage of a bash',
  'bash-time': 'time a bash takes',
  'max-hp': 'max hp',
  'max-hp-factor': 'max hp',
};

const LOAD_WORDS: Record<string, string> = {
  worn: 'worn weight',
  wielded: 'weapon’s weight',
};

/** A weapon's skill acts only on blows with that kind of weapon. */
const WITH_THE_WEAPON = new Set(['accuracy', 'blow-damage', 'strike-time']);

export function plain(key: string): string {
  return key.replaceAll('-', ' ');
}

export function capital(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

export function stepWords({ label, name }: Pick<Step, 'label' | 'name'>): string {
  if (name !== undefined) return NAMED_WORDS[label]?.(name) ?? name;
  return STEP_WORDS[label] ?? plain(label);
}

/** Those whose words as a step don't fit a sum. */
const SOURCE_WORDS: Record<string, string> = {
  'level-of-its-own': 'its own level',
  body: 'from race and levels',
  size: 'from its size',
  one: 'to start from',
  always: 'the same for everyone',
  'share-of-max-hp': 'a share of max hp each second',
};

/** What adds to a number: a skill by its name alone, for its group says that it is one. */
export function sourceWords({ label, name }: Source): string {
  if (label === 'skill' && name !== undefined) return name;
  const words = name === undefined ? SOURCE_WORDS[label] : undefined;
  return words ?? stepWords({ label, name });
}

export function effectWords({ effect }: StatEffect, { kind, stat }: Stat): string {
  const words = EFFECT_WORDS[effect] ?? plain(effect);
  if (kind !== 'skill' || !WITH_THE_WEAPON.has(effect)) return words;
  return stat === 'unarmed' ? `${words}, unarmed` : `${words} with ${stat}`;
}

export function statWords({ stat, kind }: Stat): string {
  return kind === 'load' ? (LOAD_WORDS[stat] ?? plain(stat)) : plain(stat);
}

/** An action's numbers. */
const ACTION_FACT_WORDS: Record<string, string> = {
  duration: 'Time it takes',
  speed: 'How fast it walks',
  'longest-duration': 'The longest it takes',
  loudness: 'Loudness a metre away',
  'loudness-of-a-miss': 'Loudness of a miss',
};

/** What an action needs, after "Needs". */
const NEED_WORDS: Record<string, string> = {
  'clear-way': 'nothing in the way at its start',
  'stairs-in-reach': 'stairs in reach',
  'item-on-floor': 'an item on the floor in reach',
  'carried-item': 'an item it carries',
  'wearable-item': 'an item it carries that its body can wear or wield',
  'carried-potion': 'a potion it carries',
  'equipped-item': 'an item it wears or wields',
  'skill-point': 'an unspent skill point',
  'discovered-skill': 'a skill it has discovered',
  'target-in-reach': 'a target in reach',
  'no-wall-between': 'no wall between them',
  'shield-held': 'a shield in hand',
  'throwable-item': 'an item it carries that is made to be thrown',
};

/** What an action sets off. */
const ACTION_EFFECT_WORDS: Record<string, string> = {
  step: 'Goes in a straight line, until something stops it.',
  wait: 'Lets game time pass, for as long as it chooses.',
  rest: 'Lets game time pass until something happens: a noise, a blow, or a mob that comes into sight.',
  sleep: 'Sleeps until a noise or a blow wakes it.',
  depart: 'Takes the stairs to the next level, with all it carries.',
  take: 'Takes the item up.',
  drop: 'Puts the item down where it stands.',
  equip: 'Puts the item on, and takes off what was in its place.',
  unequip: 'Takes the item off and goes on carrying it.',
  drink: 'Drinks one of a potion, which does what the potion says.',
  'raise-skill': 'Spends skill points to raise the skill, for good.',
  noise: 'Makes a noise that others hear.',
  'melee-attack': 'Strikes a blow, which may miss.',
  cleave: 'Strikes at every enemy in reach. If any is hit, all are.',
  'line-attack': 'Throws something, which may miss.',
};

/** The actions not called by their own name. */
const ACTION_WORDS: Record<string, string> = { traverse: 'Take stairs' };

export function actionWords(action: string): string {
  return ACTION_WORDS[action] ?? capital(plain(action));
}

export function actionFactWords(fact: string): string {
  return ACTION_FACT_WORDS[fact] ?? capital(plain(fact));
}

export function needWords(need: string): string {
  return NEED_WORDS[need] ?? plain(need);
}

export function actionEffectWords(effect: string): string {
  return ACTION_EFFECT_WORDS[effect] ?? `${capital(plain(effect))}.`;
}

/** "Strike: short sword". */
export function blowWords(action: string, weapon = 'natural weapon'): string {
  return `${actionWords(action)}: ${weapon}`;
}
