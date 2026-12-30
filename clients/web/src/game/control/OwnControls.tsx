import { useState } from 'react';
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import type { OwnEntity } from '../turn.ts';
import { ActionBar } from './ActionBar.tsx';
import { textList } from './itemRules.ts';
import { ItemsPanel, type ItemsPanelKind } from './ItemsPanel.tsx';
import { SkillsPanel } from './SkillsPanel.tsx';
import { UnitFrame } from './UnitFrame.tsx';
import type { Navigation } from './useNavigation.ts';

interface PanelProps {
  own: OwnEntity;
  view: ReadonlyMap<string, Resource>;
  /** What it could do now. */
  options: readonly Option[];
}

interface ControlProps extends PanelProps {
  /** The area's game time. */
  now: number | undefined;
  /** The map is centred on the own entity. */
  centred: boolean;
  onCentre: () => void;
  navigation: Navigation;
  /** The selection on the map, which `strike` aims at. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** The entity the signed-in user plays, and what it can do. */
export function OwnControls({ own, now, centred, onCentre, ...actions }: ControlProps) {
  return (
    <>
      <UnitFrame {...{ ...own, now, centred, onCentre }} onShow={actions.onSelect} />
      <ActionBar entity={own.entity} myTurn={own.myTurn} {...actions} />
    </>
  );
}

type PanelKind = ItemsPanelKind | 'skills';

/** "Skills", with the points there are to spend: "Skills (2)". */
function skillsLabel(entity: Resource): string {
  const unspent = numberField(entity, 'skillPoints') ?? 0;
  return unspent > 0 ? `Skills (${unspent})` : 'Skills';
}

/** The panels it has: only one that can `train` has skills to look at. */
function panelsOf(entity: Resource): { kind: PanelKind; label: string }[] {
  const panels: { kind: PanelKind; label: string }[] = [
    { kind: 'inventory', label: 'Inventory' },
    { kind: 'equipment', label: 'Equipment' },
  ];
  if (textList(entity, 'actions').includes('train'))
    panels.push({ kind: 'skills', label: skillsLabel(entity) });
  return panels;
}

function OpenPanel({ kind, own, view, options }: PanelProps & { kind: PanelKind }) {
  const { entity, myTurn } = own;
  if (kind === 'skills') return <SkillsPanel entity={entity} myTurn={myTurn} />;
  return <ItemsPanel {...{ kind, entity, view, options, myTurn }} />;
}

/** What the user's entity carries, wears and knows, one of them open at a time. */
export function OwnPanels(props: PanelProps) {
  const [open, setOpen] = useState<PanelKind | null>(null);
  return (
    <>
      <div className="own-panels" role="group" aria-label="Your things">
        {panelsOf(props.own.entity).map(({ kind, label }) => (
          <button
            key={kind}
            type="button"
            aria-expanded={open === kind}
            onClick={() => setOpen(open === kind ? null : kind)}
          >
            {label}
          </button>
        ))}
      </div>
      {open && <OpenPanel kind={open} {...props} />}
    </>
  );
}
