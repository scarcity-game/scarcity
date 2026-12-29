import { useMemo, useState } from 'react';
import { entityPoint } from '../../components/shapes.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField, type Point } from '../../resources/fields.ts';
import { numberAt } from '../../resources/timedEffects.ts';
import type { OwnEntity } from '../turn.ts';
import { goalAt, type Goal } from './approach.ts';
import { mobsInSight } from './mobInSight.ts';
import { arrowTarget, lengthOf, toward } from './steps.ts';
import { useCourse } from './useCourse.ts';
import { useStepKeys, type StepKeys } from './useStepKeys.ts';
import { useStepPost, type StepPost } from './useStepPost.ts';
import { isSingle, useWalk, useWalkOn, type Walking } from './useWalk.ts';
import { strideOf, type Course, type Walk } from './walk.ts';

/** How long the pointer rests on a point before the server is asked for the way there (wall ms). */
export const PREVIEW_DELAY_MS = 150;

/** What the map draws and tells while Navigate is on (world units). */
export interface NavigationOverlay {
  from: Point;
  radius: number;
  /** The way under the pointer, or what is left of the one being walked. */
  legs: readonly Point[];
  /** The creature it goes up to. */
  aim: Resource | null;
  /** The point under the pointer, null when it leaves the map. */
  onHover: (target: Point | null) => void;
  /** A click on the map: go there. */
  onGo: (target: Point) => void;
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
}

export interface Navigation {
  active: boolean;
  toggle: () => void;
  walking: boolean;
  /** The nearest mob in sight: a click on the floor is one step then. */
  mob: Resource | undefined;
  /** Why the last walk stopped, for a while. */
  stopped: string | null;
  outlook: Outlook;
  /** Null while it is off, and when it is neither the entity's turn nor walking. */
  overlay: NavigationOverlay | null;
  /** The server's refusal of the last step. */
  error: string | null;
}

/** What the area view gives: the area and what is in it, and whether the map shows it as it is now. */
export interface NavigationScene {
  area: Resource | undefined;
  view: ReadonlyMap<string, Resource>;
  /** No advance is being played on the map. */
  settled: boolean;
}

/** Whether every entity of the area is loaded: one that just appeared is fetched after the change that says so. */
function isWhole({ area, view }: NavigationScene): boolean {
  return (area?.children ?? []).every((id) => !id.startsWith('entity:') || view.has(id));
}

/** Navigate's switch, the mobs in sight, and where the pointer would lead. */
function useAim(entity: Resource | undefined, { area, view }: NavigationScene) {
  const [active, setActive] = useState(false);
  const [target, setTarget] = useState<Point | null>(null);
  const viewer = active ? entity : undefined;
  const time = numberField(area, 'time');
  const mobs = useMemo(() => (viewer ? mobsInSight(viewer, view, time) : []), [viewer, view, time]);
  const hovered = useMemo(
    () => (viewer && target ? goalAt(viewer, target, view) : null),
    [viewer, target, view],
  );
  return { active, setActive, setTarget, mobs, hovered };
}

function outlookOf(
  entity: Resource | undefined,
  time: number | undefined,
  course: Course,
  goal: Goal | null,
): Outlook {
  const { legs, aim, error } = course;
  const from = entity ? entityPoint(entity) : null;
  const length = from && legs ? lengthOf(from, legs) : null;
  const speed = numberAt(entity, 'speed', time);
  return {
    aim,
    length,
    duration: length !== null && speed ? length / speed : null,
    pending: goal !== null && legs === undefined,
    blocked: legs === null && error === null,
  };
}

/** The course's first step alone. */
function firstStep(course: Course, entity: Resource | undefined): Course {
  const from = entity && entityPoint(entity);
  const next = course.legs?.[0];
  if (!from || !next) return course;
  const to = toward(from, next, strideOf(entity, course));
  return { ...course, legs: to ? [to] : [] };
}

/**
 * What the map shows of the course: while it is asked again after a step, what the last one left of the way; and of a
 * walk that is a `single` step, that one.
 */
function shownCourse(course: Course, walk: Walk | null, single: boolean, entity?: Resource) {
  const shown = walk && !course.legs ? { ...course, legs: walk.legs } : course;
  return single ? firstStep(shown, entity) : shown;
}

type Pointer = Pick<NavigationOverlay, 'onHover' | 'onGo'>;

/** Whether a click goes somewhere: while it walks, on its turn or not, one starts a new way. */
function isUp(own: OwnEntity | null, isWalking: boolean): boolean {
  return isWalking || own?.myTurn === true;
}

function overlayOf(
  own: OwnEntity | null,
  course: Course,
  pointer: Pointer,
): NavigationOverlay | null {
  const from = own && entityPoint(own.entity);
  const radius = numberField(own?.entity, 'radius') ?? 0;
  return from && { from, radius, legs: course.legs ?? [], aim: course.aim, ...pointer };
}

interface Moves {
  step: StepPost;
  walking: Walking;
  /** Turns Navigate off. */
  leave: () => void;
}

/** What the keys do: an arrow ends a walk and steps, on the entity's turn; Esc ends a walk, else leaves Navigate. */
function stepKeys({ entity, myTurn }: OwnEntity, { step, walking, leave }: Moves): StepKeys {
  return {
    onArrow: (key) => {
      if (walking.walk) walking.end(null);
      const from = entityPoint(entity);
      const aim = from && arrowTarget(key, from);
      const to = aim && toward(from, aim, numberField(entity, 'stepReach') ?? Infinity);
      if (to && myTurn) step.post(to);
    },
    onEscape: (inField) => {
      if (walking.walk) walking.end(null);
      else if (!inField) leave();
    },
  };
}

/** Whether the entity can act now, on a view that holds all the last advance did. */
function isReady(own: OwnEntity | null, scene: NavigationScene, step: StepPost): boolean {
  return own?.myTurn === true && step.ready && isWhole(scene);
}

/** The goal walked to or under the pointer, and the way there; a walk goes on along it. */
function useGoing(own: OwnEntity | null, scene: NavigationScene, step: StepPost) {
  const entity = own?.entity;
  const aim = useAim(entity, scene);
  const walking = useWalk();
  const { walk } = walking;
  const ready = isReady(own, scene, step);
  const goal = walk?.goal ?? aim.hovered;
  const asking = { now: ready, delay: walk ? 0 : PREVIEW_DELAY_MS };
  const course = useCourse(entity, goal, scene.view, asking);
  useWalkOn(walking, { own, mobs: aim.mobs, ready, settled: scene.settled, course }, step);
  const single = walk ? walk.single : isSingle(goal, aim.mobs);
  return { ...aim, walking, goal, course: shownCourse(course, walk, single, entity) };
}

/**
 * The ways the user's entity moves. Navigate, which the action bar turns on and off: a click on the map goes to the
 * point there, or up to the creature, round walls, one short `step` after another with the way planned again before
 * each. It ends when another mob comes into sight; with one in sight, a click on the floor is a single step. And the
 * arrow keys, always: each steps 1 m.
 */
export function useNavigation(own: OwnEntity | null, scene: NavigationScene): Navigation {
  const step = useStepPost(own?.entity);
  const { active, setActive, setTarget, mobs, walking, goal, course } = useGoing(own, scene, step);
  function leave() {
    setActive(false);
    walking.end(null);
  }
  function onGo(point: Point) {
    if (own) walking.start(own.entity, goalAt(own.entity, point, scene.view), mobs);
  }
  useStepKeys(own && stepKeys(own, { step, walking, leave }));
  const isWalking = walking.walk !== null;
  const pointer = { onHover: setTarget, onGo };
  return {
    active,
    toggle: active ? leave : () => setActive(true),
    walking: isWalking,
    mob: mobs[0],
    stopped: walking.stopped,
    outlook: outlookOf(own?.entity, numberField(scene.area, 'time'), course, goal),
    overlay: active && isUp(own, isWalking) ? overlayOf(own, course, pointer) : null,
    error: step.error,
  };
}
