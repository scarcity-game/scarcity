import type { Option } from '../../api/options.ts';
import { CommandButton } from '../../keys/CommandButton.tsx';
import type { Command } from '../../keys/commands.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import type { OwnEntity } from '../turn.ts';
import { ActionGrid } from './ActionGrid.tsx';
import { optionOf } from './choices.ts';
import { textList } from './itemRules.ts';
import { ItemsPanel, type ItemsPanelKind } from './ItemsPanel.tsx';
import { SkillsPanel } from './SkillsPanel.tsx';
import { nextTarget, targetOf, targetsOf } from './target.ts';
import { TargetCard } from './TargetCard.tsx';
import { UnitFrame } from './UnitFrame.tsx';
import type { OwnActions } from './useOwnActions.ts';

interface PanelProps {
  own: OwnEntity;
  view: ReadonlyMap<string, Resource>;
  /** What it could do now. */
  options: readonly Option[];
  /** The selection on the map: the target, when it can be one. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

interface ControlProps extends PanelProps {
  /** The area's game time. */
  now: number | undefined;
  actions: OwnActions;
}

/** The entity the signed-in user plays, whom it is aimed at, and what it can do. */
export function OwnControls({ own, now, actions, ...rest }: ControlProps) {
  const { view, options, selectedId, onSelect } = rest;
  const { entity, myTurn } = own;
  const { target } = actions;
  const fights = textList(entity, 'actions').includes('strike');
  const { distance } = optionOf(options, 'strike', { target: target?.id }) ?? {};
  const selected = view.get(selectedId ?? '');
  return (
    <>
      <UnitFrame {...{ entity, myTurn, now }} onShow={onSelect} />
      {fights && <TargetCard own={entity} {...{ target, distance, now }} />}
      <ActionGrid {...{ entity, myTurn, view, options, actions, selected }} />
    </>
  );
}

export type PanelKind = ItemsPanelKind | 'skills';

/** The points there are to spend. */
function pointsHint(entity: Resource): string {
  const unspent = numberField(entity, 'skillPoints') ?? 0;
  return unspent > 0 ? `Skills (${unspent})` : 'Skills';
}

function OpenPanel({ kind, own, view, options }: PanelProps & { kind: PanelKind }) {
  const { entity, myTurn } = own;
  if (kind === 'skills') return <SkillsPanel entity={entity} myTurn={myTurn} />;
  return <ItemsPanel {...{ kind, entity, view, options, myTurn }} />;
}

interface ViewProps extends PanelProps {
  /** The panel that is open. */
  open: PanelKind | null;
  setOpen: (kind: PanelKind | null) => void;
  /** The map is centred on the own entity. */
  centred: boolean;
  onCentre: () => void;
}

/** Selects the next creature in sight, further away; null with none. */
function nextOf({ own, view, selectedId, onSelect }: PanelProps): (() => void) | null {
  const targets = targetsOf(own.entity, view);
  const next = nextTarget(targets, targetOf(targets, selectedId));
  return next ? () => onSelect(next.id) : null;
}

/** What only changes what the user sees: the panels, one of them open at a time, the target and the camera. */
export function OwnViews(props: ViewProps) {
  const { own, onSelect, centred, onCentre, open, setOpen } = props;
  function panel(kind: PanelKind & Command) {
    return {
      command: kind,
      expanded: open === kind,
      onAct: () => setOpen(open === kind ? null : kind),
    };
  }
  const { entity } = own;
  return (
    <>
      <div className="view-grid" role="toolbar" aria-label="View">
        <CommandButton command="character" onAct={() => onSelect(entity.id)} />
        <CommandButton {...panel('inventory')} />
        <CommandButton {...panel('equipment')} />
        {textList(entity, 'actions').includes('train') && (
          <CommandButton {...panel('skills')} label={pointsHint(entity)} />
        )}
        <CommandButton command="next-target" onAct={nextOf(props)} />
        <CommandButton command="centre" pressed={centred} onAct={onCentre} />
      </div>
      {open && <OpenPanel kind={open} {...props} />}
    </>
  );
}
