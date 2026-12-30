// What each action's button would do now, or why it can't. What can be done is the server's to say (`choices.ts`).
import type { ActionSpec } from '../../api/intents.ts';
import type { Odds } from '../../api/odds.ts';
import type { PickUpKind } from '../../api/way.ts';
import type { Option } from '../../api/options.ts';
import { oddsExact, oddsShort } from '../../format/oddsWords.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';
import type { Command } from '../../keys/commands.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { goalOf, type Goal } from './approach.ts';
import { choicesOf, optionOf, startable, type Choice } from './choices.ts';
import { textList } from './itemRules.ts';
import type { RestToFull } from './useRest.ts';

/** What a button does, says and is called, when that isn't the command's own name. */
export interface Deed {
  command: Command;
  hint: string;
  /** More, on hover. */
  title?: string;
  label?: string;
  pressed?: boolean;
  /** Whom it is aimed at, and with what: there are odds of it. */
  aim?: { target: string; item?: string };
  /** What to post, or to run; absent when it can't be done now. */
  spec?: ActionSpec;
  run?: () => void;
}

export interface Situation {
  entity: Resource;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  target: Resource | undefined;
  /** What is selected on the map, whatever it is. */
  selected: Resource | undefined;
  /** The odds of striking the target, and of throwing the chosen thing at it. */
  odds: { strike: Odds | null; throw: Odds | null };
  /** What there is to throw and to drink, how long to rest, and what of them is chosen. */
  missiles: { item: Resource | undefined };
  draughts: { item: Resource | undefined };
  rest: { duration: number };
  resting: RestToFull;
  /** What a walk picks up in passing. */
  wanted: readonly PickUpKind[];
  navigation: { walking: boolean; go: (goal: Goal | null) => void };
}

/** The kinds in a word each: a button has no room for more. */
const WANTED: Readonly<Record<PickUpKind, string>> = {
  throwable: 'darts',
  potion: 'potions',
  jewellery: 'rings',
  weapon: 'weapons',
  armour: 'armour',
  other: 'the rest',
};

const REFUSALS = { 'too-far': 'out of reach', 'in-the-way': 'a wall is between' } as const;

function specOf({ type, params }: Option): ActionSpec {
  return { type, params };
}

/** Something done to the target: `ready` is what it would do, `missing` why it isn't even an option. */
function aimed(
  command: Command,
  option: Option | undefined,
  { ready, missing }: { ready: string; missing: string },
): Deed {
  if (option === undefined) return { command, hint: missing };
  if (option.refusal !== undefined) return { command, hint: REFUSALS[option.refusal] };
  return { command, hint: ready, spec: specOf(option) };
}

function strike({ options, target, odds }: Situation): Deed {
  if (!target) return { command: 'strike', hint: 'nobody in sight' };
  const deed = aimed('strike', optionOf(options, 'strike', { target: target.id }), {
    ready: odds.strike ? oddsShort(odds.strike) : resourceName(target),
    missing: 'not that',
  });
  return { ...deed, title: exactly(odds.strike), aim: { target: target.id } };
}

function aimAt(target: Resource | undefined, item: Resource): Deed['aim'] {
  return target && { target: target.id, item: item.id };
}

function throwing(now: Situation): Deed {
  const { target, options } = now;
  const missile = now.missiles.item;
  if (!missile) return { command: 'throw', hint: 'nothing to throw' };
  const option = optionOf(options, 'throw', { item: missile.id, target: target?.id });
  if (option?.refusal === 'too-far')
    return { command: 'throw', hint: `it flies ${formatQuantity(option.reach ?? 0, 'length')}` };
  const { throw: odds } = now.odds;
  return {
    ...aimed('throw', option, {
      ready: odds ? oddsShort(odds) : resourceName(missile),
      missing: target ? 'not at that' : 'nobody in sight',
    }),
    title: exactly(odds),
    aim: aimAt(target, missile),
  };
}

function exactly(odds: Odds | null): string | undefined {
  return odds ? oddsExact(odds) : undefined;
}

function bash(now: Situation): Deed {
  const lent = now.options.some(({ type }) => type === 'bash');
  const missing = now.target ? 'no shield' : 'nobody in sight';
  return aimed('bash', optionOf(now.options, 'bash', { target: now.target?.id }), {
    ready: 'with your shield',
    missing: lent ? 'not that' : missing,
  });
}

/** To what is selected, else up to the target; while it walks it stops. */
function go({ entity, selected, target, navigation }: Situation): Deed {
  const command = 'go';
  if (navigation.walking)
    return { command, label: 'Stop', hint: 'on the way', run: () => navigation.go(null) };
  const to = selected && selected.id !== entity.id ? selected : target;
  const goal = to && goalOf(to);
  if (!goal) return { command, hint: 'nothing selected' };
  return { command, hint: resourceName(to), run: () => navigation.go(goal) };
}

function rest({ rest: { duration }, resting }: Situation): Deed {
  const deed: Deed = {
    command: 'rest',
    hint: formatQuantity(duration, 'time'),
    title: 'Until something happens: a noise, a blow, or a mob that comes into sight',
  };
  return resting.resting ? deed : { ...deed, spec: { type: 'rest', params: { duration } } };
}

function isWhole(entity: Resource): boolean {
  const [hp, maxHp] = [numberField(entity, 'hp'), numberField(entity, 'maxHp')];
  return hp === undefined || maxHp === undefined || hp >= maxHp;
}

function restToFull({ entity, resting }: Situation): Deed {
  const command = 'rest-to-full';
  if (resting.resting)
    return { command, label: 'Stop resting', hint: 'resting', run: () => resting.set(false) };
  if (isWhole(entity)) return { command, hint: 'at full hp' };
  return {
    command,
    hint: 'all hp back',
    title: 'Until all hp is back, or something happens',
    run: () => resting.set(true),
  };
}

function drink({ draughts: { item: draught }, options }: Situation): Deed {
  if (!draught) return { command: 'drink', hint: 'nothing to drink' };
  const option = optionOf(options, 'drink', { item: draught.id });
  return { command: 'drink', hint: shortName(draught), spec: option && specOf(option) };
}

/** "healing" for a potion of it, with how many there are: a button has no room for more. */
function shortName(item: Resource): string {
  const count = numberField(item, 'count') ?? 1;
  const name = resourceName(item).replace(/^potion of /, '');
  return count > 1 ? `${name}, ${formatNumber(count)} left` : name;
}

function nearest(now: Situation, type: string, key: string): Choice | undefined {
  return startable(choicesOf(now.options, type, key, now.view))[0];
}

function pickUp(now: Situation): Deed {
  const found = nearest(now, 'pick-up', 'item');
  if (!found) return { command: 'pick-up', hint: 'nothing in reach' };
  return { command: 'pick-up', hint: resourceName(found.aim), spec: specOf(found.option) };
}

function stairs(now: Situation): Deed {
  const found = nearest(now, 'traverse', 'stairs');
  if (!found) return { command: 'stairs', hint: 'none in reach' };
  const way = found.aim.prototype === 'stairs-up' ? 'up' : 'down';
  const { leadsTo } = found.aim;
  const hint = typeof leadsTo === 'string' ? `${way} to ${leadsTo}` : way;
  return { command: 'stairs', hint, title: hint, spec: specOf(found.option) };
}

function yell(): Deed {
  return {
    command: 'yell',
    hint: 'a loud noise',
    title: 'It wakes and draws those who hear it',
    spec: { type: 'yell', params: {} },
  };
}

/** Walks to all it knows of that the user wants picked up. */
function collect({ navigation, wanted }: Situation): Deed {
  const deed: Deed = {
    command: 'collect',
    hint: wanted.length > 0 ? wanted.map((kind) => WANTED[kind]).join(', ') : 'nothing wanted',
    title: 'Walks to what you know of and picks it up. Preferences say which kinds',
  };
  return wanted.length > 0 ? { ...deed, run: () => navigation.go({ loot: true }) } : deed;
}

/** Each action's place among the buttons, for good, and the action type that gives an entity the button. */
const PLACES: readonly { type: string; deed: (now: Situation) => Deed }[] = [
  { type: 'strike', deed: strike },
  { type: 'throw', deed: throwing },
  { type: 'bash', deed: bash },
  { type: 'step', deed: go },
  { type: 'rest', deed: rest },
  { type: 'rest', deed: restToFull },
  { type: 'drink', deed: drink },
  { type: 'pick-up', deed: pickUp },
  { type: 'traverse', deed: stairs },
  { type: 'yell', deed: yell },
  { type: 'pick-up', deed: collect },
];

/** Lent by what is carried, so they come and go: who can strike keeps a place for them. */
const LENT: ReadonlySet<string> = new Set(['throw', 'bash', 'drink']);

/** The buttons of an entity, in their places: the same ones whatever happens to it. */
export function deedsOf(now: Situation): Deed[] {
  const own = textList(now.entity, 'actions');
  return PLACES.filter(
    ({ type }) => own.includes(type) || (LENT.has(type) && own.includes('strike')),
  ).map(({ deed }) => deed(now));
}
