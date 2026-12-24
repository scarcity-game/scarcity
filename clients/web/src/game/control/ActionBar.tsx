import type { Resource } from '../../resources/cache.ts';
import { WaitAction } from '../WaitControl.tsx';
import { actionLabel } from './actionLabels.ts';
import type { ItemsPanelKind } from './ItemsPanel.tsx';
import { MoveAction } from './MoveAction.tsx';
import { skillPointsOf } from './skillRules.ts';
import { StairsAction } from './StairsAction.tsx';
import { StrikeAction } from './StrikeAction.tsx';
import type { MoveMode } from './useMoveMode.ts';

/** The panels the bar opens above itself, one at a time. */
export type PanelKind = ItemsPanelKind | 'skills';

interface Props {
  entity: Resource;
  myTurn: boolean;
  openPanel: PanelKind | null;
  onTogglePanel: (kind: PanelKind) => void;
  move: MoveMode;
  view: ReadonlyMap<string, Resource>;
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** Operated from the Inventory, Equipment and Skills panels, so they get no button of their own. */
const PANEL_ACTIONS: readonly string[] = ['pick-up', 'drop', 'equip', 'unequip', 'train'];

/** The action types the entity has, in its own order (`docs/resources.md`, `actions`). */
export function actionsOf(entity: Resource): string[] {
  const actions = entity.actions;
  return Array.isArray(actions) ? actions.filter((a): a is string => typeof a === 'string') : [];
}

/** An action the client has no input for yet: shown, so the player sees what the entity can do. */
function UnsupportedAction({ type }: { type: string }) {
  return (
    <button type="button" disabled title="Not available from the web client yet">
      {actionLabel(type)}
    </button>
  );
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
  const unspent = skillPointsOf(entity);
  return unspent > 0 ? `Skills (${unspent})` : 'Skills';
}

/**
 * One control per action type the entity has, then its panels. An action is usable
 * only on the entity's turn; the server decides whether it is valid.
 */
function Action({ type, ...props }: { type: string } & Props) {
  const { entity, myTurn, move, view, selectedId, onSelect } = props;
  switch (type) {
    case 'step':
      return <MoveAction entity={entity} myTurn={myTurn} move={move} />;
    case 'wait':
      return <WaitAction entity={entity} myTurn={myTurn} />;
    case 'strike':
      return <StrikeAction {...{ entity, myTurn, view, selectedId, onSelect }} />;
    case 'traverse':
      return <StairsAction entity={entity} myTurn={myTurn} view={view} />;
    default:
      return <UnsupportedAction type={type} />;
  }
}

export function ActionBar(props: Props) {
  const { entity, openPanel, onTogglePanel } = props;
  const actions = actionsOf(entity);
  return (
    <div className="action-bar" role="toolbar" aria-label="Actions">
      {actions
        .filter((type) => !PANEL_ACTIONS.includes(type))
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
