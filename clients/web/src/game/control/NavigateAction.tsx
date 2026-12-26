import { exactQuantity, formatQuantity, formatRoughQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { ActionError } from './ActionError.tsx';
import { KEY_STEP } from './steps.ts';
import type { Navigation, Outlook } from './useNavigation.ts';
import { sightOf } from './walk.ts';

const HELP = `Click the map to go there, round walls. The arrow keys always step ${formatQuantity(KEY_STEP, 'length')}.`;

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

/** The way under the pointer. */
function previewOf({ aim, length, duration, pending, blocked }: Outlook): string {
  if (blocked) return 'No known way there';
  if (pending) return 'Looking for a way';
  if (length) return `${aim ? `Up to ${resourceName(aim)}: ` : ''}${roughly(length, duration)}`;
  if (aim) return `${resourceName(aim)} is within reach`;
  return 'Click the map or a creature to go there; Esc to leave';
}

/** What Navigate tells beside its button. */
export function hintOf(navigation: Navigation, myTurn: boolean): Hint {
  const { walking, stopped, mob, outlook } = navigation;
  if (walking) return progressOf(outlook);
  if (stopped !== null) return { text: `Stopped: ${stopped}` };
  if (mob) return { text: `You can't navigate: ${sightOf(mob)}` };
  if (!myTurn) return { text: 'Waiting for your turn' };
  return { text: previewOf(outlook) };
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
      {navigation.active && (
        <span className="navigate-hint" role="status" title={hint.title}>
          {hint.text}
        </span>
      )}
      <ActionError entity={entity} error={navigation.error} />
    </div>
  );
}
