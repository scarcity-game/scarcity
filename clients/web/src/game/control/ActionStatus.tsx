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

/** "Up to goblin: " */
function purposeOf({ aim, oneStep }: Outlook): string {
  if (aim) return `Up to ${resourceName(aim)}: `;
  return oneStep ? 'One step: ' : '';
}

/** The way under the pointer; empty with nothing there. */
function previewOf(outlook: Outlook): string {
  const { aim, length, duration, pending, blocked } = outlook;
  if (blocked) return 'No known way there';
  if (pending) return 'Looking for a way';
  if (length) return `${purposeOf(outlook)}${roughly(length, duration)}`;
  return aim ? `${resourceName(aim)} is near enough` : '';
}

interface ActionStatusProps {
  entity: Resource;
  navigation: Navigation;
  /** Why the last rest stopped. */
  rested: string | null;
  /** The server's refusal of the last action. */
  error: string | null;
}

/** What there is to say of a walk, a rest that stopped, or the way under the pointer, the first of them. */
function hintOf({ navigation, rested }: ActionStatusProps): Hint {
  const { walking, stopped, outlook } = navigation;
  if (walking) return progressOf(outlook);
  const why = stopped ?? rested;
  return { text: why === null ? previewOf(outlook) : `Stopped: ${why}` };
}

/** One place for what the actions have to tell: a refusal, why something stopped, the way. It is there when empty too. */
export function ActionStatus(props: ActionStatusProps) {
  const { entity, navigation, error } = props;
  const refusal = error ?? navigation.error;
  if (refusal !== null)
    return (
      <p className="action-status form-error" role="alert">
        {resourceName(entity)}: {refusal}
      </p>
    );
  const hint = hintOf(props);
  return (
    <p className="action-status" role="status" title={hint.title}>
      {hint.text}
    </p>
  );
}
