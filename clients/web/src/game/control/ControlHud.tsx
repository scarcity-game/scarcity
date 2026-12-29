import { useState } from 'react';
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import type { OwnEntity } from '../turn.ts';
import { ActionBar, type PanelKind } from './ActionBar.tsx';
import { ItemsPanel } from './ItemsPanel.tsx';
import { SkillsPanel } from './SkillsPanel.tsx';
import { UnitFrame } from './UnitFrame.tsx';
import type { Navigation } from './useNavigation.ts';

interface Props {
  own: OwnEntity;
  view: ReadonlyMap<string, Resource>;
  /** What it could do now. */
  options: readonly Option[];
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

function OpenPanel(props: { kind: PanelKind } & Pick<Props, 'own' | 'view' | 'options'>) {
  const { kind, own, view, options } = props;
  const { entity, myTurn } = own;
  if (kind === 'skills') return <SkillsPanel entity={entity} myTurn={myTurn} />;
  return <ItemsPanel {...{ kind, entity, view, options, myTurn }} />;
}

/** The controls for the entity the signed-in user plays: its frame, its actions, its items and skills. */
export function ControlHud(props: Props) {
  const { own, view, options, now, centred, onCentre, navigation, selectedId, onSelect } = props;
  const [openPanel, setOpenPanel] = useState<PanelKind | null>(null);
  function toggle(kind: PanelKind) {
    setOpenPanel((open) => (open === kind ? null : kind));
  }
  return (
    <div className="control-hud">
      {openPanel && <OpenPanel kind={openPanel} own={own} view={view} options={options} />}
      <div className="control-hud-row">
        <UnitFrame {...own} now={now} centred={centred} onCentre={onCentre} onShow={onSelect} />
        <ActionBar
          entity={own.entity}
          myTurn={own.myTurn}
          openPanel={openPanel}
          onTogglePanel={toggle}
          navigation={navigation}
          view={view}
          options={options}
          selectedId={selectedId}
          onSelect={onSelect}
        />
      </div>
    </div>
  );
}
