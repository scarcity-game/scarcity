// The words of the Narrative tab: what a log entry tells the player, in the second person ("you hit the goblin!").
import { effectName } from '../format/effectWords.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../format/units.ts';
import { field, listField, numberField } from '../resources/fields.ts';
import { readEffect } from '../resources/timedEffects.ts';
import { contactPartner } from './format.ts';
import { landedKey } from './logIndex.ts';
import { heardWhat, voices } from './noiseWords.ts';
import type { LogEntry } from './types.ts';

/** A name that shows who or what it names. */
export interface Named {
  /** An id, or `landedKey` for what was thrown. */
  entity: string;
  name: string;
}

/** A rounded number, and the exact one it stands for. */
export interface Figure {
  shown: string;
  exact: string;
}

/** A piece of a sentence. */
export type Part = string | Named | Figure;

/** Who is who, at the moment of the entry being told. */
export interface Cast {
  /** The user's own entity. */
  isYou: (id: unknown) => boolean;
  /** The user has no entity in this log: they watch, and are told of everyone. */
  watching: boolean;
  /** Whether the user's entity sees it (a spectator sees everything). */
  isSeen: (id: unknown) => boolean;
  /** "you", "the goblin", "bob"; "something" for what is unknown or out of sight. */
  the: (id: unknown) => Part[];
  /** "a goblin", "an ogre", "bob". */
  a: (id: unknown) => Part[];
  /** The entry that caused this one, if it is loaded. */
  causeOf: (entry: LogEntry) => LogEntry | undefined;
  /** Which way the user's entity felt the attack of `entry` come from (`feel`); undefined when it did not. */
  cameFrom: (entry: LogEntry) => string | undefined;
}

type Tell = (entry: LogEntry, cast: Cast) => Part[] | null;

/** `say`${who} ${'dies'}!`` as parts. */
export function say(texts: TemplateStringsArray, ...values: (string | Part[])[]): Part[] {
  return texts
    .flatMap((text, i) => [text, ...[values[i] ?? []].flat()])
    .filter((part) => part !== '');
}

function figure(value: number): Part[] {
  return [{ shown: formatNumber(value), exact: exactNumber(value) }];
}

function param(entry: LogEntry, key: string): unknown {
  return field(entry.loggedEffect?.params, key);
}

/** The verb as `id` does it: "you hit", "the goblin hits". */
function verb(cast: Cast, id: unknown, you: string, others: string): string {
  return cast.isYou(id) ? you : others;
}

/** Tells `sentence` when one of `ids` is the user's entity or in its sight. */
function ifSeen(cast: Cast, ids: unknown[], sentence: Part[]): Part[] | null {
  return ids.some((id) => cast.isYou(id) || cast.isSeen(id)) ? sentence : null;
}

/** Whether `id`'s own progress is told: the user's entity's, or anyone's to a spectator. */
function isFollowed(cast: Cast, id: unknown): boolean {
  return cast.isYou(id) || cast.watching;
}

/** "you", "the goblin" as the one whose blow it is: "your", "the goblin's". */
function whose(cast: Cast, id: unknown): Part[] {
  return cast.isYou(id) ? ['your'] : say`${cast.the(id)}'s`;
}

/** "the goblin", "the goblin and the rat", "the goblin, the rat and the ogre" */
function list(cast: Cast, ids: readonly unknown[]): Part[] {
  return ids.flatMap((id, i) => {
    const between = i === ids.length - 1 ? ' and ' : ', ';
    return [...(i === 0 ? [] : [between]), ...cast.the(id)];
  });
}

/** " from the north-west"; nothing without a direction. */
function fromWhere(direction: string | undefined): string {
  return direction === undefined ? '' : ` from the ${direction}`;
}

/** "the goblin dodges your blow!": it would have hit. */
function dodge(cast: Cast, target: unknown, source: unknown, from?: string): Part[] {
  const dodges = verb(cast, target, 'dodge', 'dodges');
  return say`${cast.the(target)} ${dodges} ${whose(cast, source)} blow${fromWhere(from)}!`;
}

/** "a crushing blow", "a crit" or "a crushing crit"; null for a plain hit. */
function luckOf(result: unknown): string | null {
  const crushing = field(result, 'crushing') === true;
  if (listField(result, 'procs').includes('crit')) return crushing ? 'a crushing crit' : 'a crit';
  return crushing ? 'a crushing blow' : null;
}

/** ", a crit" at the end of a hit's sentence. */
function withLuck(result: unknown): string {
  const luck = luckOf(result);
  return luck === null ? '' : `, ${luck}`;
}

/** " the goblin takes a crit!" for one of those a cleave struck. */
function tookLuck(cast: Cast, each: unknown): Part[] {
  const luck = luckOf(each);
  const id = field<unknown>(each, 'target');
  return luck === null ? [] : say` ${cast.the(id)} ${verb(cast, id, 'take', 'takes')} ${luck}!`;
}

/** A strike at everyone in reach. */
function cleave(entry: LogEntry, cast: Cast): Part[] | null {
  const source = param(entry, 'source');
  const struck = listField(entry.result, 'struck');
  const targets = struck.map((each) => field<unknown>(each, 'target'));
  const dodged = struck.filter((each) => field(each, 'dodged') === true);
  const dodgers = dodged.map((each) => field<unknown>(each, 'target'));
  const hits = field(entry.result, 'hit') === true;
  const does = hits ? verb(cast, source, 'hit', 'hits') : verb(cast, source, 'miss', 'misses');
  const whom = hits ? targets.filter((id) => !dodgers.includes(id)) : targets;
  const from = fromWhere(cast.cameFrom(entry));
  return ifSeen(
    cast,
    [source, ...targets],
    [
      ...say`${cast.the(source)} ${does} ${list(cast, whom)}${from}!`,
      ...struck.flatMap((each) => tookLuck(cast, each)),
      ...dodgers.flatMap((id) => say` ${dodge(cast, id, source)}`),
    ],
  );
}

/** Whether the damage of `result` set off, or was negated by, the amulet charge called `name`. */
function answered(result: unknown, name: string): boolean {
  return listField(result, 'answers').includes(name);
}

/** "you swing back at the goblin and hit!": the blow an amulet strikes for whoever was just hurt. */
function swingBack(entry: LogEntry, cast: Cast): Part[] | null {
  const source = param(entry, 'source');
  const target = param(entry, 'target');
  const swings = verb(cast, source, 'swing', 'swings');
  const from = fromWhere(cast.cameFrom(entry));
  const start = say`${cast.the(source)} ${swings} back at ${cast.the(target)}${from}`;
  if (field(entry.result, 'dodged') === true)
    return ifSeen(cast, [source, target], say`${start}: ${dodge(cast, target, source)}`);
  const hits = field(entry.result, 'hit') === true;
  const does = hits ? verb(cast, source, 'hit', 'hits') : verb(cast, source, 'miss', 'misses');
  return ifSeen(cast, [source, target], say`${start} and ${does}${withLuck(entry.result)}!`);
}

/** "the goblin misses!": whom, when it isn't you, matters. So does "you" before a direction. */
function whom(cast: Cast, target: unknown, hits: boolean, from: string | undefined): Part[] {
  return !hits && cast.isYou(target) && from === undefined ? [] : say` ${cast.the(target)}`;
}

function blow(entry: LogEntry, cast: Cast): Part[] | null {
  if (answered(cast.causeOf(entry)?.result, 'swing-back')) return swingBack(entry, cast);
  const source = param(entry, 'source');
  const target = param(entry, 'target');
  const from = cast.cameFrom(entry);
  if (field(entry.result, 'dodged') === true)
    return ifSeen(cast, [source, target], dodge(cast, target, source, from));
  const shield = param(entry, 'shield') === undefined ? '' : ' with a shield';
  const hits = field(entry.result, 'hit') === true;
  const does = hits ? verb(cast, source, 'hit', 'hits') : verb(cast, source, 'miss', 'misses');
  return ifSeen(
    cast,
    [source, target],
    say`${cast.the(source)} ${does}${whom(cast, target, hits, from)}${shield}${fromWhere(from)}${withLuck(entry.result)}!`,
  );
}

function shotDoes(cast: Cast, source: unknown, hit: unknown): string {
  return typeof hit === 'string'
    ? verb(cast, source, 'hit', 'hits')
    : verb(cast, source, 'miss', 'misses');
}

function shot(entry: LogEntry, cast: Cast): Part[] | null {
  const source = param(entry, 'source');
  const hit = field(entry.result, 'hit');
  // Before a throw had a target, the log named only what was hit.
  const target = param(entry, 'target') ?? hit;
  const at = typeof target === 'string' ? say` at ${cast.the(target)}` : [];
  const thrown = field(entry.result, 'thrown');
  const what =
    typeof thrown === 'string'
      ? ['a ', { entity: landedKey(entry.seq), name: thrown }]
      : 'something';
  const throws = verb(cast, source, 'throw', 'throws');
  const dodged = field(entry.result, 'dodged') === true;
  const from = fromWhere(cast.cameFrom(entry));
  return ifSeen(
    cast,
    [source, target],
    say`${cast.the(source)} ${throws} ${what}${at}${from} and ${shotDoes(cast, source, hit)}${withLuck(entry.result)}!${dodged ? say` ${dodge(cast, target, source)}` : []}`,
  );
}

/** "your amulet saves you!": a deadly blow that did nothing. */
function saved(cast: Cast, id: unknown): Part[] | null {
  return ifSeen(cast, [id], say`${whose(cast, id)} amulet saves ${verb(cast, id, 'you', 'it')}!`);
}

function damage(entry: LogEntry, cast: Cast): Part[] | null {
  const target = param(entry, 'target');
  const before = numberField(entry.result, 'hpBefore');
  const after = numberField(entry.result, 'hpAfter');
  if (before === undefined || after === undefined) return null;
  if (answered(entry.result, 'save-soul')) return saved(cast, target);
  const absorbed = numberField(entry.result, 'absorbed') ?? 0;
  const lost = (numberField(entry.result, 'taken') ?? before - after) - absorbed;
  const takes = verb(cast, target, 'take', 'takes');
  const sentence = say`${cast.the(target)} ${takes} ${figure(lost)} damage, ${figure(after)} hp left`;
  if (absorbed === 0) return ifSeen(cast, [target], sentence);
  const shell = say`${whose(cast, target)} shell takes ${figure(absorbed)} damage`;
  return ifSeen(cast, [target], lost > 0 ? say`${shell} and breaks; ${sentence}` : shell);
}

/** A sentence about one resource the effect's params name: "you" and its verb, or the others'. */
function about(key: string, you: string, others: string): Tell {
  return (entry, cast) => {
    const id = param(entry, key);
    return ifSeen(cast, [id], say`${cast.the(id)} ${verb(cast, id, you, others)}`);
  };
}

function bleed(entry: LogEntry, cast: Cast): Part[] | null {
  const bled = typeof field(entry.result, 'blood') === 'string';
  return bled ? about('target', 'bleed', 'bleeds')(entry, cast) : null;
}

/** Only of something with hp: a spent pebble is destroyed too. */
function destroy(entry: LogEntry, cast: Cast): Part[] | null {
  return entry.type === 'death' ? about('target', 'die!', 'is destroyed!')(entry, cast) : null;
}

/** "you gain experience"; a spectator is told of all who share it. */
function experience(entry: LogEntry, cast: Cast): Part[] | null {
  const told = listField(entry.result, 'recipients')
    .map((each) => field<unknown>(each, 'entity'))
    .filter((id) => isFollowed(cast, id))
    .map((id) => say`${cast.the(id)} ${verb(cast, id, 'gain', 'gains')} experience`);
  return told.length === 0 ? null : told.flatMap((each, i) => (i === 0 ? each : [', ', ...each]));
}

function skillName(entry: LogEntry): string {
  return String(param(entry, 'skill') ?? 'something');
}

function discover(entry: LogEntry, cast: Cast): Part[] | null {
  const id = param(entry, 'entity');
  if (!isFollowed(cast, id)) return null;
  const discovers = verb(cast, id, 'discover', 'discovers');
  return say`${cast.the(id)} ${discovers} a skill: ${skillName(entry)}`;
}

function raise(entry: LogEntry, cast: Cast): Part[] | null {
  const id = param(entry, 'entity');
  if (!isFollowed(cast, id)) return null;
  const level = numberField(entry.result, 'level');
  const to = level === undefined ? '' : say` to ${figure(level)}`;
  const raises = verb(cast, id, 'raise', 'raises');
  return say`${cast.the(id)} ${raises} ${skillName(entry)}${to}`;
}

/** What someone does with an item. Who: the effect's `by`, else whoever's action caused it. */
function handling(you: string, others: string): Tell {
  return (entry, cast) => {
    const id = param(entry, 'by') ?? cast.causeOf(entry)?.resource;
    const does = verb(cast, id, you, others);
    return ifSeen(cast, [id], say`${cast.the(id)} ${does} ${cast.the(param(entry, 'item'))}`);
  };
}

/** "you drink a potion of haste"; the name shows what is left of the stack. */
function drink(entry: LogEntry, cast: Cast): Part[] | null {
  const id = field(entry.result, 'by');
  const drunk = String(field(entry.result, 'drunk') ?? 'something');
  const item = param(entry, 'item');
  const what = typeof item === 'string' ? [{ entity: item, name: drunk }] : drunk;
  return ifSeen(cast, [id], say`${cast.the(id)} ${verb(cast, id, 'drink', 'drinks')} a ${what}`);
}

/** "you gain 0.5 strength, now 3.5": what the results `before` and `after` say of a number called `what`. */
function gain(what: string, before: string, after: string): Tell {
  return (entry, cast) => {
    const id = param(entry, 'entity');
    const was = numberField(entry.result, before);
    const is = numberField(entry.result, after);
    if (was === undefined || is === undefined || is === was) return null;
    const gains = verb(cast, id, 'gain', 'gains');
    const sentence = say`${cast.the(id)} ${gains} ${figure(is - was)} ${what}, now ${figure(is)}`;
    return ifSeen(cast, [id], sentence);
  };
}

/** "haste works on you for 40 s", "regeneration (1) works on you until whole"; "again" with one of the kind before. */
function affect(entry: LogEntry, cast: Cast): Part[] | null {
  const id = param(entry, 'entity');
  const effect = readEffect(field(entry.result, 'timedEffect'));
  if (effect === null) return null;
  const { name, level, until } = effect;
  const seconds = (until ?? entry.time) - entry.time;
  const time = { shown: formatQuantity(seconds, 'time'), exact: exactQuantity(seconds, 'time') };
  const again = field(entry.result, 'again') === true ? ' again' : '';
  const long = until === undefined ? ['until whole'] : say`for ${[time]}`;
  return ifSeen(
    cast,
    [id],
    say`${effectName(name, level)} works on ${cast.the(id)}${again} ${long}`,
  );
}

function appear(entry: LogEntry, cast: Cast): Part[] | null {
  const id = field(entry.result, 'entity');
  const arrives = verb(cast, id, 'arrive', 'arrives');
  return ifSeen(cast, [id], say`${cast.a(id)} ${arrives} by the stairs`);
}

/** "you hear fighting to the north-east": only of what is out of sight, as a noise in sight has lines of its own. */
function hear(entry: LogEntry, cast: Cast): Part[] | null {
  const id = param(entry, 'listener');
  if (!isFollowed(cast, id) || param(entry, 'seen') === true) return null;
  const level = numberField(entry.loggedEffect?.params, 'loudness');
  const loudness = level === undefined ? [] : say` (loudness ${figure(level)})`;
  const hears = verb(cast, id, 'hear', 'hears');
  return say`${cast.the(id)} ${hears} ${heardWhat(entry.loggedEffect?.params)}${loudness}`;
}

/** "something hits you from the north-west": only when the attack's own line, which says it too, is not there. */
function feel(entry: LogEntry, cast: Cast): Part[] | null {
  const id = param(entry, 'target');
  if (!cast.isYou(id) || cast.causeOf(entry) !== undefined) return null;
  const does = param(entry, 'hit') === true ? 'hits' : 'misses';
  const direction = field<unknown>(entry.loggedEffect?.params, 'direction');
  const from = fromWhere(typeof direction === 'string' ? direction : undefined);
  return say`something ${does} you${from}!`;
}

/** Who yells in sight, a mob in its own voice. Steps and blows are told as such. */
function noise(entry: LogEntry, cast: Cast): Part[] | null {
  if (param(entry, 'kind') !== 'yell') return null;
  const voice = param(entry, 'voice');
  const sound = typeof voice === 'string' ? voice : 'yell';
  return about('by', `${sound}!`, `${voices(sound)}!`)(entry, cast);
}

const EFFECTS: Readonly<Record<string, Tell>> = {
  'melee-attack': blow,
  cleave,
  'line-attack': shot,
  damage,
  bleed,
  die: about('target', 'die!', 'dies!'),
  destroy,
  experience,
  'level-up': about('entity', 'gain a level', 'gains a level'),
  'discover-skill': discover,
  'raise-skill': raise,
  take: handling('pick up', 'picks up'),
  drop: handling('drop', 'drops'),
  equip: handling('put on', 'puts on'),
  unequip: handling('take off', 'takes off'),
  drink,
  heal: gain('hp', 'hpBefore', 'hpAfter'),
  affect,
  'gain-max-hp': gain('max hp', 'maxHpBefore', 'maxHpAfter'),
  'gain-strength': gain('strength', 'strengthBefore', 'strengthAfter'),
  'gain-experience': about('entity', 'gain experience', 'gains experience'),
  depart: about('entity', 'leave by the stairs', 'leaves by the stairs'),
  appear,
  hear,
  noise,
  feel,
};

/** Whether `effect` is a noise heard, or what one set off: the first teaches the listener a skill. */
function isOfNoise(effect: LogEntry, cast: Cast): boolean {
  return [effect, cast.causeOf(effect)].some((each) => each?.loggedEffect?.type === 'hear');
}

/** What cut an action short by its `cause`: what it ran into, a blow, or a noise. */
function stopped(entry: LogEntry, cause: LogEntry | undefined, cast: Cast): Part[] | null {
  if (cause?.kind === 'effect')
    return [`the ${isOfNoise(cause, cast) ? 'noise' : 'blow'} interrupts you`];
  if (cause?.kind !== 'contact') return null;
  const partner = contactPartner(cause, entry.resource);
  return partner === null ? null : say`you bump into ${cast.the(partner)}`;
}

/** What stopped the user's own entity; at rest it may be a mob that came into sight. */
function interrupted(entry: LogEntry, cast: Cast): Part[] | null {
  if (!cast.isYou(entry.resource)) return null;
  const comer = field(entry.result, 'sees');
  if (typeof comer === 'string') return say`you stop resting: ${cast.a(comer)} comes into sight`;
  return stopped(entry, cast.causeOf(entry), cast);
}

/**
 * What `entry` tells the player, or null when it tells nothing: the bookkeeping (intents, starts and ends, ageing,
 * snapshots), what the rules skipped, and what happens out of their sight. The Game tab has all of it.
 */
export function tell(entry: LogEntry, cast: Cast): Part[] | null {
  if (entry.kind === 'action-interrupted') return interrupted(entry, cast);
  if (entry.kind !== 'effect' || field(entry.result, 'skipped') !== undefined) return null;
  return EFFECTS[entry.loggedEffect?.type ?? '']?.(entry, cast) ?? null;
}
