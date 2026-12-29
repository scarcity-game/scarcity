// What a log entry's `result` says, one reader per kind of entry (docs/log.md, "Kinds") or effect
// (docs/action-types.md, "Effects"). What the result lacks is undefined, or null for a point.
import { field, listField, pointOf, textField, type Point } from '../resources/fields.ts';
import type { LogEntry } from './types.ts';

/** An action that ended, or was cut short: whether it got where it was going, and where it stopped. */
export interface StopResult {
  reached: boolean | undefined;
  stoppedAt: Point | null;
}

export function stopResult({ result }: LogEntry): StopResult {
  return {
    reached: field<boolean>(result, 'reached'),
    stoppedAt: pointOf(field(result, 'stoppedAt')),
  };
}

/** A channel that moved on: where it got to, and whether it was stopped there. */
export interface ProgressResult {
  at: Point | null;
  blocked: boolean;
}

export function progressResult({ result }: LogEntry): ProgressResult {
  return { at: pointOf(field(result, 'at')), blocked: field(result, 'blocked') === true };
}

/** The ids of what a `contact` is between: entities, and `boundary` for the area's edge. */
export function contactResources({ result }: LogEntry): readonly unknown[] {
  return listField(result, 'resources');
}

/** `line-attack`: the id of what it hit, or where it landed. */
export interface LineAttackResult {
  hit: string | undefined;
  point: Point | null;
}

export function lineAttackResult({ result }: LogEntry): LineAttackResult {
  return { hit: textField(result, 'hit'), point: pointOf(field(result, 'point')) };
}

/** `die`: the id of the corpse it left, or why it was skipped. */
export interface DieResult {
  corpse: string | undefined;
  skipped: string | undefined;
}

export function dieResult({ result }: LogEntry): DieResult {
  return { corpse: textField(result, 'corpse'), skipped: textField(result, 'skipped') };
}

/** `bleed`: the id of the blood, the wall it is on, if any, and where; or why it was skipped. */
export interface BleedResult {
  blood: string | undefined;
  on: string | undefined;
  at: Point | null;
  skipped: string | undefined;
}

export function bleedResult({ result }: LogEntry): BleedResult {
  return {
    blood: textField(result, 'blood'),
    on: textField(result, 'on'),
    at: pointOf(field(result, 'at')),
    skipped: textField(result, 'skipped'),
  };
}

/** `next-stage`: the prototypes it went from and into, or why it was skipped. */
export interface NextStageResult {
  from: string | undefined;
  into: string | undefined;
  skipped: string | undefined;
}

export function nextStageResult({ result }: LogEntry): NextStageResult {
  return {
    from: textField(result, 'from'),
    into: textField(result, 'into'),
    skipped: textField(result, 'skipped'),
  };
}

/** `depart`: the id of the area it left for. */
export function departedToArea({ result }: LogEntry): string | undefined {
  return textField(result, 'toArea');
}
