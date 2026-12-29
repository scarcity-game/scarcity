import { exactQuantity, formatQuantity, formatRoughQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { ActionError } from './ActionError.tsx';
import { StopAtSelect } from './StopAtSelect.tsx';
import { KEY_STEP } from './steps.ts';
import type { Navigation, Outlook } from './useNavigation.ts';

const HELP = `Click the map to go there, round walls, or a creature to go up to it, and after it if it runs. With a mob in sight, a click on the floor is one step. The arrow keys always step ${formatQuantity(KEY_STEP, 'length')}.`;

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
function invitation(mob: Resource | undefined): string {
  return mob
    ? 'Click a creature to go up to it, or the floor for one step'
    : 'Click the map or a creature to go there; Esc to leave';
}

/** "Up to goblin: " */
function purposeOf(aim: Resource | null, mob: Resource | undefined): string {
  if (aim) return `Up to ${resourceName(aim)}: `;
  return mob ? 'One step: ' : '';
}

/** The way under the pointer. */
function previewOf(outlook: Outlook, mob: Resource | undefined): string {
  const { aim, length, duration, pending, blocked } = outlook;
  if (blocked) return 'No known way there';
  if (pending) return 'Looking for a way';
  if (length) return `${purposeOf(aim, mob)}${roughly(length, duration)}`;
  return aim ? `${resourceName(aim)} is near enough` : invitation(mob);
}

/** What Navigate tells beside its button. */
export function hintOf(navigation: Navigation, myTurn: boolean): Hint {
  const { walking, stopped, mob, outlook } = navigation;
  if (walking) return progressOf(outlook);
  if (stopped !== null) return { text: `Stopped: ${stopped}` };
  if (!myTurn) return { text: 'Waiting for your turn' };
  return { text: previewOf(outlook, mob) };
}

/** The action bar's `step`: Navigate turns going where the map is clicked on and off. */
export function NavigateAction(props: {
  entity: Resource;
  myTurn: boolean;
  navigation: Navigation;
}) {
  const { entity, myTurn, navigation } = props;
  const hint = hintOf(navigation, myTurn);
  return (
    <div className="navigate-control" role="group" aria-label="Navigate">
      <button
        type="button"
        aria-pressed={navigation.active}
        title={HELP}
        onClick={navigation.toggle}
      >
        Navigate
      </button>
      {navigation.active && <StopAtSelect />}
      {navigation.active && (
        <span className="navigate-hint" role="status" title={hint.title}>
          {hint.text}
        </span>
      )}
      <ActionError entity={entity} error={navigation.error} />
    </div>
  );
}
