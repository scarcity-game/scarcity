import { exactQuantity, formatQuantity, formatRoughQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { Navigation, Outlook } from './useNavigation.ts';

interface Hint {
  text: string;
  /** The exact numbers. */
  title?: string;
}

/** "7.4 m, 7.4 s to go": a number the game holds, so the exact one is on hover. */
function progressOf({ length, duration }: Outlook): Hint {
  if (length === null || duration === null) return { text: 'On the way; Esc to stop' };
  return {
    text: `${formatQuantity(length, 'length')}, ${formatQuantity(duration, 'time')} to go; Esc to stop`,
    title: `${exactQuantity(length, 'length')}, ${exactQuantity(duration, 'time')}`,
  };
}

/** "2.9 m, 2.9 s": rough, because it follows the pointer. */
function roughly(length: number, duration: number | null): string {
  const far = formatRoughQuantity(length, 'length');
  return duration === null ? far : `${far}, ${formatRoughQuantity(duration, 'time')}`;
}

/** What a click does with nothing under the pointer. */
function invitation(mobInSight: boolean): string {
  return mobInSight
    ? 'Click a creature to go up to it, or the floor for one step'
    : 'Click the map or a creature to go there; Esc to leave';
}

/** "Up to goblin: " */
function purposeOf({ aim, oneStep }: Outlook): string {
  if (aim) return `Up to ${resourceName(aim)}: `;
  return oneStep ? 'One step: ' : '';
}

/** The way under the pointer. */
function previewOf(outlook: Outlook, mobInSight: boolean): string {
  const { aim, length, duration, pending, blocked } = outlook;
  if (blocked) return 'No known way there';
  if (pending) return 'Looking for a way';
  if (length) return `${purposeOf(outlook)}${roughly(length, duration)}`;
  return aim ? `${resourceName(aim)} is near enough` : invitation(mobInSight);
}

/** What there is to say of going somewhere. */
function hintOf(navigation: Navigation, myTurn: boolean): Hint {
  const { walking, stopped, mobInSight, outlook } = navigation;
  if (walking) return progressOf(outlook);
  if (stopped !== null) return { text: `Stopped: ${stopped}` };
  if (!myTurn) return { text: 'Waiting for your turn' };
  return { text: previewOf(outlook, mobInSight) };
}

interface ActionStatusProps {
  entity: Resource;
  myTurn: boolean;
  navigation: Navigation;
  /** Why the last rest stopped. */
  rested: string | null;
  /** The server's refusal of the last action. */
  error: string | null;
}

/** One place for what the actions have to tell: a refusal, why something stopped, the way. It is there when empty too. */
export function ActionStatus({ entity, myTurn, navigation, rested, error }: ActionStatusProps) {
  const refusal = error ?? navigation.error;
  const isGoing = navigation.active || navigation.walking;
  const hint = isGoing ? hintOf(navigation, myTurn) : { text: rested ? `Stopped: ${rested}` : '' };
  if (refusal !== null)
    return (
      <p className="action-status form-error" role="alert">
        {resourceName(entity)}: {refusal}
      </p>
    );
  return (
    <p className="action-status" role="status" title={hint.title}>
      {hint.text}
    </p>
  );
}
