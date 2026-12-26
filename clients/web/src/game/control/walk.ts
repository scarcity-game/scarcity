// Walking a way, one short `step` at a time: when to take the next one, and what ends it.
import { positionOf, type Point } from '../../components/shapes.ts';
import { indefinite } from '../../log/narrative.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { OwnEntity } from '../turn.ts';
import type { Goal } from './approach.ts';
import { apart, toward } from './steps.ts';

/**
 * The most game seconds one step of a walk takes. A mob that comes into sight doesn't interrupt a step, so this is how
 * long the character may walk on in its sight.
 */
export const WALK_STEP_SECONDS = 1;

/** A step that ended this near where it was to end (metres) got there. */
const THERE = 1e-6;

/** A walk under way. */
export interface Walk {
  /** The character that walks. */
  entity: string;
  goal: Goal;
  /** Its hp when it last chose to go on: less than that is being hurt. */
  hp: number | undefined;
  /** Where its last step was to end; null before the first. */
  heading: Point | null;
  /** What was left of the way at the last step: drawn until the next is known. */
  legs: Point[];
}

/** The way there as it is known: the legs left, null for no way, undefined while the server is asked. */
export interface Course {
  legs: Point[] | null | undefined;
  /** The creature it leads up to. */
  aim: Resource | null;
  error: string | null;
  /** The creature it led up to isn't there any more. */
  lost: boolean;
}

/** All that decides whether a walk goes on. */
export interface Situation {
  own: OwnEntity | null;
  /** A mob in the character's sight. */
  mob: Resource | undefined;
  /** It is its turn, no step is in flight, and the view holds everything the last advance did. */
  ready: boolean;
  /** The map has finished playing the last advance. */
  settled: boolean;
  course: Course;
}

/** `why` is what the player is told; null for nothing: it got there, or there is nobody to walk. */
export type Verdict =
  { kind: 'wait' } | { kind: 'step'; to: Point } | { kind: 'stop'; why: string | null };

const WAIT: Verdict = { kind: 'wait' };

function stop(why: string | null): Verdict {
  return { kind: 'stop', why };
}

/** "a goblin is in sight" */
export function sightOf(mob: Resource): string {
  return `${indefinite(mob)} ${resourceName(mob)} is in sight`;
}

export function hpOf(entity: Resource): number | undefined {
  return numberField(entity, 'hp');
}

function isHurt(walk: Walk, entity: Resource): boolean {
  return walk.hp !== undefined && (hpOf(entity) ?? 0) < walk.hp;
}

/** Whether the last step ended short of where it was to end. */
function wasCutShort(walk: Walk, at: Point): boolean {
  return walk.heading !== null && apart(at, walk.heading) > THERE;
}

/** How far one step of a walk goes, in metres. */
function strideOf(entity: Resource): number {
  const walked = (numberField(entity, 'speed') ?? 0) * WALK_STEP_SECONDS;
  return Math.min(walked, numberField(entity, 'stepReach') ?? Infinity);
}

/** The next step along `legs`; the end of the walk when none is left. */
function stepAlong(legs: readonly Point[], entity: Resource, at: Point): Verdict {
  const next = legs.find((end) => apart(at, end) > 0);
  const to = next && toward(at, next, strideOf(entity));
  return to ? { kind: 'step', to } : stop(null);
}

/** Why the course ends the walk short of its goal; null when it doesn't. */
function deadEnd({ lost, error, legs }: Course): string | null {
  if (lost) return 'it is gone';
  if (error !== null) return error;
  return legs === null ? 'no known way there' : null;
}

/** Why the walk may not go on, whatever its way; null when it may. */
function hindrance(walk: Walk, entity: Resource, mob: Resource | undefined): string | null {
  if (isHurt(walk, entity)) return 'you were hurt';
  return mob ? sightOf(mob) : null;
}

/** The walk's next step on the entity's turn, everything the last one did being known. */
function goOn(walk: Walk, entity: Resource, at: Point, { settled, course }: Situation): Verdict {
  if (wasCutShort(walk, at)) return stop('the step was cut short');
  const ended = deadEnd(course);
  if (ended !== null) return stop(ended);
  return course.legs && settled ? stepAlong(course.legs, entity, at) : WAIT;
}

/** What `walk` does now. */
export function judge(walk: Walk, situation: Situation): Verdict {
  const entity = situation.own?.entity;
  const at = entity && positionOf(entity);
  if (!at || entity.id !== walk.entity) return stop(null);
  const hindered = hindrance(walk, entity, situation.mob);
  if (hindered !== null) return stop(hindered);
  return situation.ready ? goOn(walk, entity, at, situation) : WAIT;
}
