// The parts of a creature's sheet that have a window of their own, by name: `max-hp`, `armour:slashing`,
// `accuracy:strike`, `fact:strike:duration`, `stat:dexterity`, `action:step`.
import type {
  ActionSheet,
  Breakdown,
  CreatureSheet,
  Source,
  Stat,
  StatEffect,
  Step,
  Unit,
} from '../api/sheet.ts';
import type { Quantity } from '../format/units.ts';
import { plainNumber, quantityOf, type Shown } from './facts.ts';
import { actionFactWords, actionWords } from './sheetWords.ts';

/** A derived number of a sheet: what it is called, and in what it is measured. */
export interface SheetNumber {
  title: string;
  breakdown: Breakdown;
  quantity?: Quantity;
  /** Made in a way no sum says: it is shown as its steps. */
  stepwise?: boolean;
}

export const QUANTITIES: Partial<Record<Unit, Quantity>> = {
  s: 'time',
  m: 'length',
  'm/s': 'speed',
  hp: 'hp',
};

export function shownIn(value: number, quantity: Quantity | undefined): Shown {
  return quantity === undefined ? plainNumber(value) : quantityOf(value, quantity);
}

function healthNumber({ health }: CreatureSheet, part: string): SheetNumber | undefined {
  if (!health) return undefined;
  if (part === 'max-hp') return { title: 'max hp', breakdown: health.maxHp, quantity: 'hp' };
  return { title: 'regeneration', breakdown: health.hpPerSecond, quantity: 'regeneration' };
}

function levelNumber({ level }: CreatureSheet, part: string): SheetNumber | undefined {
  const breakdown = part === 'left' ? level?.left : level?.toNext;
  const title = part === 'left' ? 'experience to the next level' : 'experience for the level';
  return breakdown && { title, breakdown, stepwise: true };
}

/** What no action has: by the part's name. */
const NUMBERS: Record<string, (sheet: CreatureSheet, of: string) => SheetNumber | undefined> = {
  'max-hp': (sheet) => healthNumber(sheet, 'max-hp'),
  regeneration: (sheet) => healthNumber(sheet, 'regeneration'),
  left: (sheet) => levelNumber(sheet, 'left'),
  'to-next': (sheet) => levelNumber(sheet, 'to-next'),
  evasion: ({ defence }) => ({ title: 'evasion', breakdown: defence.evasion }),
  hearing: ({ senses }) => ({ title: 'hearing', breakdown: senses.hearing }),
  vision: ({ senses: { vision } }) =>
    vision && { title: 'sight', breakdown: vision, quantity: 'length' },
  armour: ({ defence }, type) => {
    const breakdown = defence.mitigation.find(({ damageType }) => damageType === type)?.armour;
    return breakdown && { title: `armour against ${type}`, breakdown };
  },
};

function blowNumber({ action, description }: ActionSheet, kind: string): SheetNumber | undefined {
  const { blow } = description;
  if (!blow) return undefined;
  const name = actionWords(action).toLowerCase();
  if (kind === 'accuracy') return { title: `accuracy, ${name}`, breakdown: blow.accuracy };
  return { title: `damage, ${name}`, breakdown: blow.damageDraw.mean, quantity: 'hp' };
}

function factNumber({ action, description }: ActionSheet, fact = ''): SheetNumber | undefined {
  const found = description.facts.find((each) => each.fact === fact);
  return (
    found && {
      title: `${actionWords(action)}: ${actionFactWords(fact).toLowerCase()}`,
      breakdown: found.breakdown,
      quantity: QUANTITIES[found.unit],
    }
  );
}

export function actionOf(sheet: CreatureSheet, action: string): ActionSheet | undefined {
  return sheet.actions.find((each) => each.action === action);
}

/** The number called `part`; undefined when the creature has none. */
export function numberOf(sheet: CreatureSheet, part: string): SheetNumber | undefined {
  const [kind = '', of = '', fact] = part.split(':');
  const plain = NUMBERS[kind];
  if (plain) return plain(sheet, of);
  const action = actionOf(sheet, of);
  if (!action) return undefined;
  if (kind === 'fact') return factNumber(action, fact);
  return kind === 'accuracy' || kind === 'damage' ? blowNumber(action, kind) : undefined;
}

/** Whether there is nothing to open: a given, which nothing else has a part in. */
export function isGiven({ sources }: Breakdown): boolean {
  const [only] = sources;
  return sources.length === 1 && only?.steps === undefined && only?.name === undefined;
}

export function statOf(sheet: CreatureSheet, stat: string): Stat | undefined {
  return sheet.stats.find((each) => each.stat === stat);
}

/** Those of `steps` that come to `stat`, when they start from it. */
function upToStat(steps: readonly Step[], { stat, value }: Stat): Step[] | undefined {
  const [first] = steps;
  if (first?.operation !== 'base' || (first.name ?? first.label) !== stat) return undefined;
  const end = steps.findIndex(({ result }) => result === value);
  return end < 0 ? undefined : steps.slice(0, end + 1);
}

/** The steps that `stat` comes from, among `steps` or in one of theirs; undefined when it isn't in them. */
function stepsOfStat(steps: readonly Step[], stat: Stat): Step[] | undefined {
  return (
    upToStat(steps, stat) ??
    steps
      .map(({ steps: inner }) => inner && stepsOfStat(inner, stat))
      .find((found) => found !== undefined)
  );
}

/** Where the level of an attribute or a skill comes from: what works on it now is in every number it has a part in. */
export function sourcesOfStat(stat: Stat): Source[] {
  const steps = stat.effects
    .map(({ breakdown }) => stepsOfStat(breakdown.steps, stat))
    .find((found) => found !== undefined);
  if (!steps) return [{ label: 'level-of-its-own', adds: stat.value }];
  return steps.map(({ label, name, operation, value, result }, index) => ({
    ...(index === 0 ? { label: 'level-of-its-own' } : { label, name }),
    ...(operation === 'multiply' ? { share: value - 1 } : {}),
    adds: result - (steps[index - 1]?.result ?? 0),
  }));
}

/** The numbers that the effects of a stat are on. */
const PART_OF_EFFECT: Record<string, string> = {
  accuracy: 'accuracy:strike',
  'blow-damage': 'damage:strike',
  'blow-damage-below': 'damage:strike',
  'blow-damage-above': 'damage:strike',
  'strike-time': 'fact:strike:duration',
  'throw-accuracy': 'accuracy:throw',
  'throw-damage': 'damage:throw',
  'throw-damage-below': 'damage:throw',
  'throw-damage-above': 'damage:throw',
  'throw-range': 'fact:throw:reach',
  'throw-time': 'fact:throw:duration',
  'bash-accuracy': 'accuracy:bash',
  'bash-damage': 'damage:bash',
  'bash-time': 'fact:bash:duration',
  'step-noise': 'fact:step:loudness',
  'shield-evasion': 'evasion',
  'worn-load': 'evasion',
  'max-hp-factor': 'max-hp',
};

/** A weapon's skill does nothing for a blow with another kind of weapon. */
function isOfAnotherSkill(sheet: CreatureSheet, { kind, stat }: Stat, part: string): boolean {
  const struckWith = actionOf(sheet, part.split(':')[1] ?? '')?.description.blow?.skill;
  return kind === 'skill' && struckWith !== undefined && struckWith !== stat;
}

/** The part that `effect` of `stat` is on; undefined when the creature has none now, as without that weapon in hand. */
export function partOfEffect(
  sheet: CreatureSheet,
  stat: Stat,
  { effect }: StatEffect,
): string | undefined {
  const part = PART_OF_EFFECT[effect] ?? effect;
  if (isOfAnotherSkill(sheet, stat, part)) return undefined;
  return numberOf(sheet, part) && part;
}

/** What `effect` changes its number by, as a share of it. */
export function shareOfEffect({ operation, breakdown: { value } }: StatEffect): number {
  if (operation === 'add') return value;
  return (operation === 'divide' ? 1 / value : value) - 1;
}

/** Diminishing returns: `ln(1 + input / scale)`. */
export interface Curve {
  /** The key of what is put in. */
  of: string;
  input: number;
  scale: number;
}

/** The curve that `steps` end with, if they do. */
export function curveIn(steps: readonly Step[] = []): Curve | undefined {
  const [first] = steps;
  const [before, last] = steps.slice(-2);
  if (!first || !before || last?.operation !== 'soft') return undefined;
  return { of: first.name ?? first.label, input: before.result, scale: last.value };
}

/** The curve of a stat's effect: that of the one thing it adds to 1, or of all of it. */
export function curveOfEffect({ operation, breakdown: { steps } }: StatEffect): Curve | undefined {
  if (operation === 'add') return curveIn(steps);
  return operation === 'multiply' && steps.length === 2 ? curveIn(steps[1]?.steps) : undefined;
}

export function sourceKey({ label, name }: Source): string {
  return name ?? label;
}

/** The curve behind the share that `source` has of a part. */
export function curveOf(sheet: CreatureSheet, part: string, source: string): Curve | undefined {
  const stat = part.startsWith('stat:') ? statOf(sheet, part.slice('stat:'.length)) : undefined;
  if (stat) {
    const effect = stat.effects.find((each) => each.effect === source);
    return effect && curveOfEffect(effect);
  }
  const sources = numberOf(sheet, part)?.breakdown.sources;
  return curveIn(sources?.find((each) => sourceKey(each) === source)?.steps);
}

/** The scale of the armour's curve: of a blow, `1 - 1 / (1 + ln(1 + armour / scale))` is stopped. */
export function armourScale(steps: readonly Step[]): number | undefined {
  for (const { operation, value, steps: inner } of steps) {
    const found = operation === 'soft' ? value : inner && armourScale(inner);
    if (found !== undefined) return found;
  }
  return undefined;
}
