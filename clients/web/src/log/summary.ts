// What a log entry says, as a sentence a player reads. The entry as logged is `describe` (format.ts), in its details.
import { actionObject, actionWords, spaced } from '../format/actionWords.ts';
import { formatNumber } from '../format/units.ts';
import { field, numberField } from '../resources/fields.ts';
import { contactPartner, entityOf } from './format.ts';
import type { LogEntry } from './types.ts';

/** A piece of a sentence: text, or a resource shown by its name. */
export type Part = string | { entity: string };

type EntryOf = ((seq: number) => LogEntry | undefined) | undefined;

function named(id: unknown): Part {
  return typeof id === 'string' && id !== '' ? { entity: id } : 'something';
}

/** `say`${who} hits ${whom}`` as parts. */
function say(texts: TemplateStringsArray, ...values: Part[]): Part[] {
  return texts.flatMap((text, i) => [text, values[i] ?? '']).filter((part) => part !== '');
}

/** " goblin", " swords", or nothing: what the action is done to. */
function objectParts(params: unknown): Part[] {
  const object = actionObject(params);
  if (object === null) return [];
  return [' ', 'skill' in object ? object.skill : named(object.id)];
}

interface Effect {
  params: unknown;
  result: unknown;
  /** Who or what the effect is about. */
  about: Part;
  entry: LogEntry;
}

function meleeText({ params, result }: Effect): Part[] {
  const source = named(field(params, 'source'));
  const target = named(field(params, 'target'));
  const withShield = field(params, 'shield') === undefined ? '' : ' with a shield';
  return field(result, 'hit') === true
    ? say`${source} hits ${target}${withShield}`
    : say`${source} misses ${target}${withShield}`;
}

function shotText({ params, result }: Effect): Part[] {
  const source = named(field(params, 'source'));
  const hit = field(result, 'hit');
  return typeof hit === 'string' ? say`${source} hits ${named(hit)}` : say`${source} hits nothing`;
}

function damageText({ about, result }: Effect): Part[] {
  const after = numberField(result, 'hpAfter');
  const before = numberField(result, 'hpBefore');
  if (after === undefined || before === undefined) return say`${about} is damaged`;
  const taken = numberField(result, 'taken') ?? before - after;
  return say`${about} takes ${formatNumber(taken)} damage, ${formatNumber(after)} hp left`;
}

function bleedText({ about, result }: Effect): Part[] {
  return typeof field(result, 'blood') === 'string'
    ? say`${about} bleeds`
    : say`${about} does not bleed`;
}

function stageText({ about, result }: Effect): Part[] {
  const into = field(result, 'into');
  return typeof into === 'string'
    ? say`${about} turns into ${spaced(into)}`
    : say`${about} is gone`;
}

/** "alice gains 0.14 levels", one after the other for each that shares it. */
function experienceText({ result }: Effect): Part[] {
  const recipients = field<unknown>(result, 'recipients');
  if (!Array.isArray(recipients) || recipients.length === 0) return ['nobody gains experience'];
  return recipients.flatMap((each: unknown, i) => {
    const gained = (numberField(each, 'levelAfter') ?? 0) - (numberField(each, 'levelBefore') ?? 0);
    const who = named(field(each, 'entity'));
    return say`${i === 0 ? '' : ', '}${who} gains ${formatNumber(gained)} levels`;
  });
}

function numberText(value: unknown, key: string): string {
  const found = numberField(value, key);
  return found === undefined ? '?' : formatNumber(found);
}

function levelUpText({ params }: Effect): Part[] {
  return say`${named(field(params, 'entity'))} reaches level ${numberText(params, 'level')}`;
}

function skillText(params: unknown): string {
  return String(field(params, 'skill') ?? 'a skill');
}

function discoverText({ params }: Effect): Part[] {
  return say`${named(field(params, 'entity'))} discovers ${skillText(params)}`;
}

function raiseText({ params, result }: Effect): Part[] {
  const who = named(field(params, 'entity'));
  return say`${who} raises ${skillText(params)} to ${numberText(result, 'level')}`;
}

function itemText(done: string): (effect: Effect) => Part[] {
  return ({ params }) => say`${named(field(params, 'item'))} ${done}`;
}

function takeText({ params }: Effect): Part[] {
  return say`${named(field(params, 'by'))} takes ${named(field(params, 'item'))}`;
}

function createText({ entry }: Effect): Part[] {
  return say`${named(entry.changes.find((change) => change.op === 'created')?.id)} appears`;
}

const EFFECTS: Readonly<Record<string, (effect: Effect) => Part[]>> = {
  'melee-attack': meleeText,
  'line-attack': shotText,
  damage: damageText,
  bleed: bleedText,
  die: ({ about }) => say`${about} dies`,
  destroy: ({ about }) => say`${about} is gone`,
  'next-stage': stageText,
  experience: experienceText,
  'level-up': levelUpText,
  'discover-skill': discoverText,
  'raise-skill': raiseText,
  take: takeText,
  drop: itemText('is dropped'),
  equip: itemText('is put on'),
  unequip: itemText('is taken off'),
  depart: ({ params }) => say`${named(field(params, 'entity'))} leaves by the stairs`,
  appear: ({ result }) => say`${named(field(result, 'entity'))} arrives`,
  create: createText,
  'create-item': createText,
  break: () => ['something lands'],
  settle: () => ['something comes to rest'],
};

function effectText(entry: LogEntry): Part[] {
  const { type = 'effect', params } = entry.loggedEffect ?? {};
  const id = entityOf(entry);
  const effect: Effect = { params, result: entry.result, about: named(id), entry };
  const skipped = field(entry.result, 'skipped');
  if (typeof skipped === 'string') return say`${effect.about}: no ${spaced(type)} (${skipped})`;
  const text = EFFECTS[type];
  if (text) return text(effect);
  return id === null ? [spaced(type)] : say`${effect.about}: ${spaced(type)}`;
}

/** What a moving entity ran into: ", bumping into pillar". */
function bumpParts(contact: LogEntry, mover: string | null): Part[] {
  const partner = contactPartner(contact, mover);
  return partner === null ? [", at the area's edge"] : say`, bumping into ${named(partner)}`;
}

function causeOf({ cause }: LogEntry, entryOf: EntryOf): LogEntry | undefined {
  return cause === null ? undefined : entryOf?.(cause);
}

/** Why an action was cut short: a contact, or an effect (", by a blow"). */
function interruptionParts(entry: LogEntry, entryOf: EntryOf): Part[] {
  const cause = causeOf(entry, entryOf);
  if (cause?.kind === 'contact') return bumpParts(cause, entry.resource);
  const type = cause?.loggedEffect?.type;
  if (type === undefined) return [];
  return [type === 'damage' ? ', by a blow' : `, by ${spaced(type)}`];
}

function actionText(entry: LogEntry, entryOf: EntryOf): Part[] | null {
  const { type = 'something', params } = entry.actionInProgress ?? {};
  const who = named(entry.resource);
  const { does, doing } = actionWords(type);
  const object = objectParts(params);
  switch (entry.kind) {
    case 'action-start':
      return [...say`${who} ${does}`, ...object];
    case 'action-progress':
      return [...say`${who} is still ${doing}`, ...object];
    case 'action-end':
      return [...say`${who} finishes ${doing}`, ...object];
    case 'action-cancelled':
      return [...say`${who} is gone while ${doing}`, ...object];
    case 'action-interrupted':
      return [
        ...say`${who} is stopped while ${doing}`,
        ...object,
        ...interruptionParts(entry, entryOf),
      ];
    default:
      return null;
  }
}

function intentText({ resource, actionSpec }: LogEntry): Part[] {
  const { plain } = actionWords(actionSpec?.type ?? 'act');
  return [...say`${named(resource)} decides to ${plain}`, ...objectParts(actionSpec?.params)];
}

function contactText(entry: LogEntry): Part[] {
  const partner = contactPartner(entry, entry.resource);
  const what = partner === null ? "the area's edge" : named(partner);
  return say`${named(entry.resource)} touches ${what}`;
}

const KINDS: Readonly<Record<string, (entry: LogEntry) => Part[]>> = {
  effect: effectText,
  intent: intentText,
  contact: contactText,
  snapshot: () => ['the whole area is recorded'],
  queue: () => ['the turn order is worked out'],
  'catch-up': () => ['time passes'],
};

/** The entry as a sentence. `entryOf` finds its cause, which says what cut an action short. */
export function summarise(entry: LogEntry, entryOf?: EntryOf): Part[] {
  return KINDS[entry.kind]?.(entry) ?? actionText(entry, entryOf) ?? [spaced(entry.kind)];
}
