import type { Resource } from '../../resources/cache.ts';
import { WaitAction } from '../WaitControl.tsx';
import { actionLabel } from './actionLabels.ts';
import type { ItemsPanelKind } from './ItemsPanel.tsx';
import { MoveAction } from './MoveAction.tsx';
import { StairsAction } from './StairsAction.tsx';
import { StrikeAction } from './StrikeAction.tsx';
import type { MoveMode } from './useMoveMode.ts';

interface Props {
  entity: Resource;
  myTurn: boolean;
  openPanel: ItemsPanelKind | null;
  onTogglePanel: (kind: ItemsPanelKind) => void;
  move: MoveMode;
  view: ReadonlyMap<string, Resource>;
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** Operated from the Inventory and Equipment panels, so they get no button of their own. */
const PANEL_ACTIONS: readonly string[] = ['pick-up', 'drop', 'equip', 'unequip'];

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
  props: { kind: ItemsPanelKind; label: string } & Pick<Props, 'openPanel' | 'onTogglePanel'>,
) {
  const { kind, label, openPanel, onTogglePanel } = props;
  return (
    <button type="button" aria-expanded={openPanel === kind} onClick={() => onTogglePanel(kind)}>
      {label}
    </button>
  );
}

/**
 * One control per action type the entity has, then Inventory and Equipment. An action is usable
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
  return (
    <div className="action-bar" role="toolbar" aria-label="Actions">
      {actionsOf(entity)
        .filter((type) => !PANEL_ACTIONS.includes(type))
        .map((type) => (
          <Action key={type} type={type} {...props} />
        ))}
      <span className="action-bar-gap" />
      <PanelToggle kind="inventory" label="Inventory" {...{ openPanel, onTogglePanel }} />
      <PanelToggle kind="equipment" label="Equipment" {...{ openPanel, onTogglePanel }} />
    </div>
  );
}
