import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import { WaitAction } from '../WaitControl.tsx';
import type { ItemsPanelKind } from './ItemsPanel.tsx';
import { NavigateAction } from './NavigateAction.tsx';
import { RestAction } from './RestAction.tsx';
import { StairsAction } from './StairsAction.tsx';
import { StrikeAction } from './StrikeAction.tsx';
import { ThrowAction } from './ThrowAction.tsx';
import type { Navigation } from './useNavigation.ts';
import { YellAction } from './YellAction.tsx';

/** The panels the bar opens above itself, one at a time. */
export type PanelKind = ItemsPanelKind | 'skills';

interface Props {
  entity: Resource;
  myTurn: boolean;
  openPanel: PanelKind | null;
  onTogglePanel: (kind: PanelKind) => void;
  navigation: Navigation;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** Operated from the Inventory, Equipment and Skills panels, so they get no button of their own. */
const PANEL_ACTIONS: readonly string[] = ['pick-up', 'drop', 'equip', 'unequip', 'train'];

/** The action types the entity has, in its own order (`docs/actions.md`, "Actions"). */
export function actionsOf(entity: Resource): string[] {
  const actions = entity.actions;
  return Array.isArray(actions)
    ? actions.filter((action): action is string => typeof action === 'string')
    : [];
}

/** One that can `rest` has no use for a plain `wait`, which is an npc's and an older character's. */
function isRested(actions: readonly string[]): boolean {
  return actions.includes('rest');
}

function PanelToggle(
  props: { kind: PanelKind; label: string } & Pick<Props, 'openPanel' | 'onTogglePanel'>,
) {
  const { kind, label, openPanel, onTogglePanel } = props;
  return (
    <button type="button" aria-expanded={openPanel === kind} onClick={() => onTogglePanel(kind)}>
      {label}
    </button>
  );
}

/** "Skills", with the points there are to spend: "Skills (2)". */
function skillsLabel(entity: Resource): string {
  const unspent = numberField(entity, 'skillPoints') ?? 0;
  return unspent > 0 ? `Skills (${unspent})` : 'Skills';
}

/**
 * The control of an action type: none for one that can't be done from here (nothing to strike or
 * throw, no stairs) or that the client has no input for. It is usable only on the entity's
 * turn; the server decides whether it is valid.
 */
function Action({ type, ...props }: { type: string } & Props) {
  const { entity, myTurn, navigation, view, options, selectedId, onSelect } = props;
  switch (type) {
    case 'step':
      return <NavigateAction {...{ entity, myTurn, navigation }} />;
    case 'rest':
      return <RestAction {...{ entity, myTurn, view }} held={navigation.walking} />;
    case 'wait':
      return <WaitAction entity={entity} myTurn={myTurn} held={navigation.walking} />;
    case 'strike':
      return <StrikeAction {...{ entity, myTurn, view, options, selectedId, onSelect }} />;
    case 'throw':
      return <ThrowAction {...{ entity, myTurn, view, options, selectedId, onSelect }} />;
    case 'traverse':
      return <StairsAction {...{ entity, myTurn, view, options }} />;
    case 'yell':
      return <YellAction entity={entity} myTurn={myTurn} held={navigation.walking} />;
    default:
      return null;
  }
}

export function ActionBar(props: Props) {
  const { entity, openPanel, onTogglePanel } = props;
  const actions = actionsOf(entity);
  return (
    <div className="action-bar" role="toolbar" aria-label="Actions">
      {actions
        .filter((type) => !PANEL_ACTIONS.includes(type) && !(type === 'wait' && isRested(actions)))
        .map((type) => (
          <Action key={type} type={type} {...props} />
        ))}
      <span className="action-bar-gap" />
      <PanelToggle kind="inventory" label="Inventory" {...{ openPanel, onTogglePanel }} />
      <PanelToggle kind="equipment" label="Equipment" {...{ openPanel, onTogglePanel }} />
      {actions.includes('train') && (
        <PanelToggle kind="skills" label={skillsLabel(entity)} {...{ openPanel, onTogglePanel }} />
      )}
    </div>
  );
}
