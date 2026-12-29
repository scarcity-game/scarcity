import { useMemo, useRef, useState } from 'react';
import type { Option } from '../../api/options.ts';
import { entityPoint } from '../../components/shapes.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { numberField, type Point } from '../../resources/fields.ts';
import { numberAt } from '../../resources/timedEffects.ts';
import type { OwnEntity } from '../turn.ts';
import { destinationOf, goalAt, type Goal } from './approach.ts';
import { arrowTarget, lengthOf, toward } from './steps.ts';
import { useStepKeys, type StepKeys } from './useStepKeys.ts';
import { useStepPost, type StepPost } from './useStepPost.ts';
import { useWalk, useWalkOn, type Walking } from './useWalk.ts';
import { useWay, type WayAnswer } from './useWay.ts';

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
  /** A click takes only one step there. */
  oneStep: boolean;
}

export interface Navigation {
  active: boolean;
  toggle: () => void;
  walking: boolean;
  /** A mob is in sight: a click on the floor is one step then. */
  mobInSight: boolean;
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
  /** What the user's entity could do now. */
  options: readonly Option[];
  /** No advance is being played on the map. */
  settled: boolean;
}

/** Whether every entity of the area is loaded: one that just appeared is fetched after the change that says so. */
function isWhole({ area, view }: NavigationScene): boolean {
  return (area?.children ?? []).every((id) => !id.startsWith('entity:') || view.has(id));
}

/** A mob as it is now, not as it was last seen: the view holds no other that is out of sight. */
function isMobInSight(resource: Resource): boolean {
  return resource.entityKind === 'mob' && !isRemembered(resource);
}

/** Navigate's switch, and where the pointer would lead. */
function useAim(entity: Resource | undefined, view: NavigationScene['view']) {
  const [active, setActive] = useState(false);
  const [target, setTarget] = useState<Point | null>(null);
  const hovered = useMemo(
    () => (active && entity && target ? goalAt(entity, target, view) : null),
    [active, entity, target, view],
  );
  const mobInSight = useMemo(
    () => active && [...view.values()].some((resource) => isMobInSight(resource)),
    [active, view],
  );
  return { active, setActive, setTarget, mobInSight, hovered };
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

/** What the server is asked for `goal`, with the distance the user chose. */
function useDestination(
  entity: Resource | undefined,
  goal: Goal | null,
  options: readonly Option[],
) {
  const [stopAt] = usePreference(PREFS.stopAt);
  return useMemo(
    () => (entity && goal ? destinationOf(goal, stopAt, options) : null),
    [entity, goal, stopAt, options],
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
  const { view, options, settled } = scene;
  const aim = useAim(entity, view);
  const walking = useWalk();
  const { walk } = walking;
  const goal = walk ? walk.goal : aim.hovered;
  const destination = useDestination(entity, goal, options);
  const { isCurrent, canAct } = readinessOf(own, scene, step);
  useWalkOn(walking, { entity, view, isCurrent, ready: canAct && settled, destination }, step);
  const answer = useWay(entity, walk || canAct ? destination : null, walk ? 0 : PREVIEW_DELAY_MS);
  const course = courseOf(answer, aimOf(goal, view));
  const legs = useLastKnown(walk?.goal, course.legs);
  return { ...aim, walking, goal, course: { ...course, legs } };
}

/**
 * The ways the user's entity moves. Navigate, which the action bar turns on and off: a click on the map goes to the
 * point there, or up to the creature, a step at a time for as long as the server says that there is more. And the arrow
 * keys, always: each steps 1 m.
 */
export function useNavigation(own: OwnEntity | null, scene: NavigationScene): Navigation {
  const step = useStepPost(own?.entity);
  const { active, setActive, setTarget, mobInSight, walking, goal, course } = useGoing(
    own,
    scene,
    step,
  );
  function leave() {
    setActive(false);
    walking.end(null);
  }
  function onGo(point: Point) {
    if (own) walking.start(own.entity, goalAt(own.entity, point, scene.view));
  }
  useStepKeys(own && stepKeys(own, { step, walking, leave }));
  const isWalking = walking.walk !== null;
  const pointer = { onHover: setTarget, onGo };
  return {
    active,
    toggle: active ? leave : () => setActive(true),
    walking: isWalking,
    mobInSight,
    stopped: walking.stopped,
    outlook: outlookOf(own?.entity, numberField(scene.area, 'time'), course, goal),
    overlay: active && isUp(own, isWalking) ? overlayOf(own, course, pointer) : null,
    error: step.error,
  };
}
