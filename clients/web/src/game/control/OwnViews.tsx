import { ChatButton } from '../../chat/ChatButton.tsx';
import { CommandButton } from '../../keys/CommandButton.tsx';
import type { LogPlace } from '../../log/LogDock.tsx';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import type { Windows } from '../../windows/useWindows.ts';
import { textList } from './itemRules.ts';
import { nextTarget, targetOf, targetsOf } from './target.ts';

/** "Skills", with the points there are to spend: "Skills (2)". */
function skillsLabel(entity: Resource): string {
  const unspent = numberField(entity, 'skillPoints') ?? 0;
  return unspent > 0 ? `Skills (${unspent})` : 'Skills';
}

interface OwnViewsProps {
  entity: Resource;
  view: ReadonlyMap<string, Resource>;
  windows: Windows;
  selectedId: string | null;
  onSelect: (entityId: string) => void;
  /** The map is centred on the own entity. */
  centred: boolean;
  onCentre: () => void;
  log: LogPlace;
}

/** Selects the next creature in sight, further away; null with none. */
function nextOf({ entity, view, selectedId, onSelect }: OwnViewsProps): (() => void) | null {
  const targets = targetsOf(entity, view);
  const next = nextTarget(targets, targetOf(targets, selectedId));
  return next ? () => onSelect(next.id) : null;
}

/** What only changes what the user sees: the windows of their own things, the target and the camera. */
export function OwnViews(props: OwnViewsProps) {
  const { entity, windows, centred, onCentre, log } = props;
  const [nearbyHidden, setNearbyHidden] = usePreference(PREFS.nearbyHidden);
  function opening(kind: 'character' | 'inventory' | 'equipment' | 'skills') {
    return {
      command: kind,
      expanded: windows.isOpen({ kind }),
      onAct: () => windows.toggle({ kind }),
    };
  }
  return (
    <div className="view-grid" role="toolbar" aria-label="View">
      <CommandButton {...opening('character')} />
      <CommandButton {...opening('inventory')} />
      <CommandButton {...opening('equipment')} />
      {textList(entity, 'actions').includes('train') && (
        <CommandButton {...opening('skills')} label={skillsLabel(entity)} />
      )}
      <CommandButton
        command="nearby"
        expanded={!nearbyHidden}
        onAct={() => setNearbyHidden(!nearbyHidden)}
      />
      <CommandButton command="log" expanded={log.isShown} onAct={log.toggle} />
      <ChatButton windows={windows} />
      <CommandButton command="next-target" onAct={nextOf(props)} />
      <CommandButton command="centre" pressed={centred} onAct={onCentre} />
    </div>
  );
}

/** What a user without a character here has of it: the chat. */
export function SpectatorViews({ windows }: { windows: Windows }) {
  return (
    <div className="view-grid" role="toolbar" aria-label="View">
      <ChatButton windows={windows} />
    </div>
  );
}
