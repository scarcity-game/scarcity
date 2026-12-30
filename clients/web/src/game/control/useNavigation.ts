import { useMemo, useRef, useState } from 'react';
import { entityPoint } from '../../components/shapes.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField, type Point } from '../../resources/fields.ts';
import { numberAt } from '../../resources/timedEffects.ts';
import type { OwnEntity } from '../turn.ts';
import { destinationOf, type Goal } from './approach.ts';
import { arrowTarget, lengthOf, toward } from './steps.ts';
import { useStepKeys, type StepKeys } from './useStepKeys.ts';
import { useStepPost, type StepPost } from './useStepPost.ts';
import { useWalk, useWalkOn, type Walking } from './useWalk.ts';
import { useWay, type WayAnswer } from './useWay.ts';

/** The way the map draws (world units). */
export interface ShownWay {
  from: Point;
  radius: number;
  /** The way under the pointer, or what is left of the one being walked. */
  legs: readonly Point[];
  /** The creature it goes up to. */
  aim: Resource | null;
}

/** What there is to say about the way under the pointer, or the one being walked. */
export interface Outlook {
  aim: Resource | null;
  /** Metres and game seconds left; null when no way is known (yet). */
  length: number | null;
  duration: number | null;
  /** The server is being asked. */
  pending: boolean;
  /** There is no way there. */
  blocked: boolean;
  /** A walk takes only one step there. */
  oneStep: boolean;
}

export interface Navigation {
  walking: boolean;
  /** Why the last walk stopped, for a while. */
  stopped: string | null;
  outlook: Outlook;
  /** Null with no way to show. */
  way: ShownWay | null;
  /** The server's refusal of the last step. */
  error: string | null;
  /** Shows the way to where the pointer rests; null when it has left. */
  preview: (goal: Goal | null) => void;
  /** Walks there, whatever it walked before; null stops. */
  go: (goal: Goal | null) => void;
}

/** What the area view gives: the area and what is in it, and whether the map shows it as it is now. */
export interface NavigationScene {
  area: Resource | undefined;
  view: ReadonlyMap<string, Resource>;
  /** The map has at most one advance left to play, the one it is playing. */
  settled: boolean;
  /** What is chosen to throw: how near a walk up to throw it has to come. */
  missile: string | undefined;
}

/** Whether every entity of the area is loaded: one that just appeared is fetched after the change that says so. */
function isWhole({ area, view }: NavigationScene): boolean {
  return (area?.children ?? []).every((id) => !id.startsWith('entity:') || view.has(id));
}

/** The way walked or under the pointer, as far as it is known. */
interface Course {
  /** The creature it leads up to. */
  aim: Resource | null;
  /** The legs left: null for no way, undefined while the server is asked. */
  legs: readonly Point[] | null | undefined;
  oneStep: boolean;
  error: string | null;
}

function courseOf(answer: WayAnswer | undefined, aim: Resource | null): Course {
  const way = answer?.way;
  return {
    aim,
    legs: way ? way.legs : answer && null,
    oneStep: way?.oneStep === true,
    error: answer?.error ?? null,
  };
}

function outlookOf(
  entity: Resource | undefined,
  time: number | undefined,
  course: Course,
  goal: Goal | null,
): Outlook {
  const { legs, aim, oneStep, error } = course;
  const from = entity ? entityPoint(entity) : null;
  const length = from && legs ? lengthOf(from, legs) : null;
  const speed = numberAt(entity, 'speed', time);
  return {
    aim,
    oneStep,
    length,
    duration: length !== null && speed ? length / speed : null,
    pending: goal !== null && legs === undefined,
    blocked: legs === null && error === null,
  };
}

function wayOf(own: OwnEntity | null, { legs, aim }: Course): ShownWay | null {
  const from = own && entityPoint(own.entity);
  const radius = numberField(own?.entity, 'radius') ?? 0;
  return from && { from, radius, legs: legs ?? [], aim };
}

interface Moves {
  step: StepPost;
  walking: Walking;
}

/** What the keys do: an arrow ends a walk and steps, on the entity's turn. */
function stepKeys({ entity, myTurn }: OwnEntity, { step, walking }: Moves): StepKeys {
  return {
    onArrow: (key) => {
      if (walking.walk) walking.end(null);
      const from = entityPoint(entity);
      const aim = from && arrowTarget(key, from);
      const to = aim && toward(from, aim, numberField(entity, 'stepReach') ?? Infinity);
      if (to && myTurn) step.post(to);
    },
  };
}

/** What the server is asked for `goal`, by what a right click on a creature is to do. */
function useDestination(goal: Goal | null, missile: string | undefined) {
  const [click] = usePreference(PREFS.creatureClick);
  const [pickUp] = usePreference(PREFS.pickUp);
  return useMemo(
    () => goal && { ...destinationOf(goal, click, missile), pickUp },
    [goal, click, missile, pickUp],
  );
}

/** `legs`, or while they are asked again after a step to the same `goal`, those known last. */
function useLastKnown(goal: Goal | undefined, legs: Course['legs']): Course['legs'] {
  const last = useRef({ goal, legs });
  if (legs !== undefined || last.current.goal !== goal) last.current = { goal, legs };
  return goal ? last.current.legs : legs;
}

function aimOf(goal: Goal | null, view: NavigationScene['view']): Resource | null {
  return goal && 'creature' in goal ? (view.get(goal.creature) ?? null) : null;
}

/** Whether the view holds all the last advance did, and whether the entity can act on it. */
function readinessOf(own: OwnEntity | null, scene: NavigationScene, step: StepPost) {
  const isCurrent = step.ready && isWhole(scene);
  return { isCurrent, canAct: isCurrent && own?.myTurn === true };
}

/** The goal walked to or under the pointer, and the way there; a walk goes on along it. */
function useGoing(own: OwnEntity | null, scene: NavigationScene, step: StepPost) {
  const entity = own?.entity;
  const { view, settled, missile } = scene;
  const [previewed, preview] = useState<Goal | null>(null);
  const walking = useWalk();
  const { walk } = walking;
  const { isCurrent, canAct } = readinessOf(own, scene, step);
  const goal = walk?.goal ?? (canAct ? previewed : null);
  const destination = useDestination(goal, missile);
  useWalkOn(walking, { entity, view, isCurrent, ready: canAct && settled, destination }, step);
  const answer = useWay(entity, destination);
  const course = courseOf(answer, aimOf(goal, view));
  const legs = useLastKnown(walk?.goal, course.legs);
  return { preview, walking, goal, course: { ...course, legs } };
}

/**
 * The ways the user's entity moves. To a goal, a stretch at a time for as long as the server says that there is more; the
 * way there shows while the pointer rests on it. And the arrow keys, always: each steps 1 m.
 */
export function useNavigation(own: OwnEntity | null, scene: NavigationScene): Navigation {
  const step = useStepPost(own?.entity);
  const { preview, walking, goal, course } = useGoing(own, scene, step);
  function go(to: Goal | null) {
    if (own && to) walking.start(own.entity, to);
    else if (walking.walk) walking.end(null);
  }
  useStepKeys(own && stepKeys(own, { step, walking }));
  return {
    walking: walking.walk !== null,
    stopped: walking.stopped,
    outlook: outlookOf(own?.entity, numberField(scene.area, 'time'), course, goal),
    way: goal && wayOf(own, course),
    error: step.error,
    preview,
    go,
  };
}
