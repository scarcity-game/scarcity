import { useAuth } from '../auth/AuthProvider.tsx';
import { ChatWindow } from '../chat/ChatWindow.tsx';
import type { Option } from '../api/options.ts';
import { optionOf } from '../game/control/choices.ts';
import type { Picked } from '../game/control/EquipmentPanel.tsx';
import { ItemsPanel } from '../game/control/ItemsPanel.tsx';
import { SettingsWindow, type Means } from '../game/control/SettingsWindow.tsx';
import { SkillsPanel } from '../game/control/SkillsPanel.tsx';
import { labelOf } from '../keys/commands.ts';
import { ownEntity, type OwnEntity } from '../game/turn.ts';
import { ChildList } from '../inspector/ChildList.tsx';
import { ResourceIcon } from '../inspector/EntityPanel.tsx';
import { Inspector } from '../inspector/Inspector.tsx';
import { OddsWindow } from '../inspector/OddsWindow.tsx';
import { partTitle, PartWindow } from '../inspector/PartWindow.tsx';
import type { Selection } from '../inspector/useSelection.ts';
import type { LogPlace } from '../log/LogDock.tsx';
import { LogPanel, type LogPanelProps } from '../log/LogPanel.tsx';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { nameWithLevel } from '../resources/creatureLevel.ts';
import { resourceName } from '../resources/resourceName.ts';
import {
  keyOfWindow,
  type OddsSpec,
  type OwnSpec,
  type PartSpec,
  type Windows,
  type WindowSpec,
} from '../windows/useWindows.ts';
import { WindowFrame, type WindowFrameProps } from '../windows/WindowFrame.tsx';
import type { AreaScene } from './areaScene.ts';
import type { Following } from './useFollowing.ts';

export interface AreaWindowsProps {
  gameId: string;
  scene: AreaScene;
  selection: Selection;
  following: Following;
  windows: Windows;
  /** The user's own entity while they play it, and what it could do now. */
  own: OwnEntity | null;
  options: readonly Option[];
  isStale: (id: string) => boolean;
  /** What the user chose for the buttons. */
  means: Means;
  log: LogPanelProps;
  logPlace: LogPlace;
}

/** The user's own entity, in a replay and once the game is over too. */
function useOwnResource({ area, view }: AreaScene): Resource | undefined {
  const { user } = useAuth();
  return user === null ? undefined : ownEntity(area, view, user.id)?.entity;
}

/** Opens the Equipment window with `item` picked, when the user's entity could put it on or take it off. */
function equipmentFor({ own, options, windows }: AreaWindowsProps, item: string) {
  const change = (['equip', 'unequip'] as const).find((type) => optionOf(options, type, { item }));
  if (own === null || change === undefined) return undefined;
  return { change, open: () => windows.show({ kind: 'equipment', picked: { item } }) };
}

function ThingBody({ shown, ...props }: AreaWindowsProps & { shown: Resource }) {
  const { gameId, scene, selection, following, isStale } = props;
  const own = useOwnResource(scene);
  return (
    <Inspector
      {...{ shown, gameId, own, isStale }}
      equipment={equipmentFor(props, shown.id)}
      resources={scene.view}
      onSelect={selection.select}
      following={own === undefined ? following : undefined}
      live={scene.live}
      now={scene.now}
    />
  );
}

const TITLES = {
  character: 'Character',
  inventory: 'Inventory',
  equipment: 'Equipment',
  skills: 'Skills',
  stash: 'On the ground',
  log: 'Log',
} as const;

/** The windows about the user's own entity: they need one that is played. */
function OwnBody({ spec, own, ...props }: AreaWindowsProps & { spec: OwnSpec; own: OwnEntity }) {
  const { scene, options } = props;
  const { entity, myTurn } = own;
  function onOpen(id: string) {
    props.windows.show({ kind: 'thing', id });
  }
  function onPick(picked: Picked | undefined) {
    props.windows.show({ kind: 'equipment', picked });
  }
  const acting = { entity, myTurn, options, view: scene.view, onOpen, onPick };
  switch (spec.kind) {
    case 'character':
      return <ThingBody {...props} own={own} shown={entity} />;
    case 'skills':
      return <SkillsPanel entity={entity} myTurn={myTurn} />;
    case 'inventory':
      return <ItemsPanel {...acting} kind="inventory" />;
    case 'equipment':
      return <ItemsPanel {...acting} kind="equipment" picked={spec.picked} />;
    case 'stash':
      return <ItemsPanel {...acting} kind="stash" stash={scene.view.get(spec.id)} />;
  }
}

/** The log, large: put back, it is under the actions again. */
function LogFrame({ windows, log, logPlace }: AreaWindowsProps) {
  return (
    <WindowFrame
      {...{ name: 'log', title: TITLES.log, windows }}
      onDock={() => windows.close('log')}
      onClose={logPlace.hide}
    >
      <LogPanel {...log} />
    </WindowFrame>
  );
}

interface SheetWindowProps extends AreaWindowsProps {
  spec: PartSpec | OddsSpec;
  frame: FrameProps;
}

/** A creature there are numbers of: in sight, and as it is now. */
function inSight({ scene }: AreaWindowsProps, id: string): Resource | undefined {
  const found = scene.view.get(id);
  return found && scene.live && !isRemembered(found) ? found : undefined;
}

/** One part of a creature's sheet. */
function PartFrame({ spec, frame, ...props }: SheetWindowProps & { spec: PartSpec }) {
  const entity = inSight(props, spec.id);
  const known = props.scene.view.get(spec.id);
  const title = `${known ? resourceName(known) : 'Gone'}: ${partTitle(spec.part, spec.source)}`;
  return (
    <WindowFrame {...frame} title={title}>
      {entity ? <PartWindow {...{ entity, ...spec }} /> : <OutOfSight />}
    </WindowFrame>
  );
}

/** What one creature would do to another. */
function OddsFrame({ spec, frame, ...props }: SheetWindowProps & { spec: OddsSpec }) {
  const { view } = props.scene;
  const striker = inSight(props, spec.id);
  const target = inSight(props, spec.target);
  const item = view.get(spec.item ?? '');
  const [who, whom] = [spec.id, spec.target].map((id) => {
    const known = view.get(id);
    return known ? resourceName(known) : 'someone';
  });
  const deed =
    spec.item === undefined ? 'strikes' : `throws ${item ? resourceName(item) : 'it'} at`;
  const there = striker && target && (spec.item === undefined || item);
  return (
    <WindowFrame {...frame} title={`${who} ${deed} ${whom}`}>
      {there ? <OddsWindow {...{ striker, target, item }} /> : <OutOfSight />}
    </WindowFrame>
  );
}

function OutOfSight() {
  return <p>It is not in sight any more.</p>;
}

type FrameProps = Pick<WindowFrameProps, 'name' | 'windows' | 'onClose'>;

/** What was selected and kept open. */
function ThingFrame({ id, frame, ...props }: AreaWindowsProps & { id: string; frame: FrameProps }) {
  const { view } = props.scene;
  const shown = view.get(id);
  return (
    <WindowFrame
      {...frame}
      title={shown ? nameWithLevel(shown, props.scene.view) : 'Gone'}
      label={shown && resourceName(shown, view)}
      icon={shown && <ResourceIcon resource={shown} resources={view} size={24} />}
    >
      {shown ? <ThingBody {...props} shown={shown} /> : <OutOfSight />}
    </WindowFrame>
  );
}

/** One of the user's own things; none while they play nobody here. */
function OwnFrame({ spec, frame, own, ...props }: AreaWindowsProps & OwnFrameProps) {
  if (own === null) return null;
  return (
    <WindowFrame {...frame} title={TITLES[spec.kind]}>
      <OwnBody {...props} own={own} spec={spec} />
    </WindowFrame>
  );
}

interface OwnFrameProps {
  spec: OwnSpec;
  frame: FrameProps;
}

/** A window that was opened; it follows the game, and says so when what it shows is gone. */
function OpenWindow({ spec, ...props }: AreaWindowsProps & { spec: WindowSpec }) {
  const { windows } = props;
  const name = keyOfWindow(spec);
  const frame = { name, windows, onClose: () => windows.close(name) };
  if (spec.kind === 'log') return <LogFrame {...props} />;
  if (spec.kind === 'chat') return <ChatWindow {...frame} />;
  if (spec.kind === 'settings')
    return (
      <WindowFrame {...frame} title={`${labelOf(spec.of)}: settings`}>
        <SettingsWindow of={spec.of} means={props.means} />
      </WindowFrame>
    );
  if (spec.kind === 'thing') return <ThingFrame {...props} id={spec.id} frame={frame} />;
  if (spec.kind === 'part') return <PartFrame {...props} {...{ spec, frame }} />;
  if (spec.kind === 'odds') return <OddsFrame {...props} {...{ spec, frame }} />;
  return <OwnFrame {...props} {...{ spec, frame }} />;
}

/** What is selected: it changes with the selection, until it is kept open as a window of its own. */
function SelectedWindow(props: AreaWindowsProps) {
  const { scene, selection, windows } = props;
  const shown = scene.view.get(selection.selectedId ?? '');
  if (!shown) return null;
  const kept: WindowSpec = { kind: 'thing', id: shown.id };
  return (
    <WindowFrame
      {...{ name: 'selected', windows }}
      title={nameWithLevel(shown, props.scene.view)}
      icon={<ResourceIcon resource={shown} resources={scene.view} size={24} />}
      label="Selected"
      onClose={() => selection.select(null)}
      // It is kept: else it would go with the selection.
      onPopOut={() => {
        windows.show(kept);
        windows.popOut(keyOfWindow(kept), resourceName(shown, scene.view));
      }}
      extra={
        <button
          type="button"
          title="Keeps it open beside the next thing you select"
          onClick={() => windows.show(kept)}
        >
          Keep
        </button>
      }
    >
      <ThingBody {...props} shown={shown} />
    </WindowFrame>
  );
}

/** What is in the area, near the user's own entity first when they say so. */
function Nearby({ scene, selection }: AreaWindowsProps) {
  const own = useOwnResource(scene);
  const [hidden] = usePreference(PREFS.nearbyHidden);
  if (!scene.area || (own && hidden)) return null;
  return (
    <section className="nearby" aria-label="Nearby">
      <h2>Nearby</h2>
      <ChildList
        parent={scene.area}
        resources={scene.view}
        own={own}
        selectedId={selection.selectedId}
        onSelect={selection.select}
      />
    </section>
  );
}

/** What the user looks at: what is near, what is selected, and the windows they opened, the newest first. */
export function AreaWindows(props: AreaWindowsProps) {
  return (
    <>
      <Nearby {...props} />
      <div className="docked-windows">
        <SelectedWindow {...props} />
        {[...props.windows.open].reverse().map((spec) => (
          <OpenWindow key={keyOfWindow(spec)} {...props} spec={spec} />
        ))}
      </div>
    </>
  );
}
