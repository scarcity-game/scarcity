import { useAuth } from '../auth/AuthProvider.tsx';
import type { Option } from '../api/options.ts';
import { ItemsPanel } from '../game/control/ItemsPanel.tsx';
import { SkillsPanel } from '../game/control/SkillsPanel.tsx';
import { ownEntity, type OwnEntity } from '../game/turn.ts';
import { ChildList } from '../inspector/ChildList.tsx';
import { ResourceIcon } from '../inspector/EntityPanel.tsx';
import { Inspector } from '../inspector/Inspector.tsx';
import type { Selection } from '../inspector/useSelection.ts';
import type { LogPlace } from '../log/LogDock.tsx';
import { LogPanel, type LogPanelProps } from '../log/LogPanel.tsx';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import type { Resource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';
import { keyOfWindow, type Windows, type WindowSpec } from '../windows/useWindows.ts';
import { WindowFrame } from '../windows/WindowFrame.tsx';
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
  log: LogPanelProps;
  logPlace: LogPlace;
}

/** The user's own entity, in a replay and once the game is over too. */
function useOwnResource({ area, view }: AreaScene): Resource | undefined {
  const { user } = useAuth();
  return user === null ? undefined : ownEntity(area, view, user.id)?.entity;
}

function ThingBody({ shown, ...props }: AreaWindowsProps & { shown: Resource }) {
  const { gameId, scene, selection, following, isStale } = props;
  const own = useOwnResource(scene);
  return (
    <Inspector
      {...{ shown, gameId, own, isStale }}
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
function OwnBody({ spec, own, ...props }: AreaWindowsProps & { spec: WindowSpec; own: OwnEntity }) {
  const { scene, options } = props;
  const { entity, myTurn } = own;
  const acting = { entity, myTurn, options, view: scene.view };
  switch (spec.kind) {
    case 'character':
      return <ThingBody {...props} own={own} shown={entity} />;
    case 'skills':
      return <SkillsPanel entity={entity} myTurn={myTurn} />;
    case 'inventory':
    case 'equipment':
      return <ItemsPanel {...acting} kind={spec.kind} />;
    case 'stash':
      return <ItemsPanel {...acting} kind="stash" stash={scene.view.get(spec.id)} />;
    case 'log':
    case 'thing':
      return null;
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

/** A window that was opened; it follows the game, and says so when what it shows is gone. */
function OpenWindow({ spec, ...props }: AreaWindowsProps & { spec: WindowSpec }) {
  const { windows, scene, own } = props;
  const name = keyOfWindow(spec);
  const frame = { name, windows, onClose: () => windows.close(name) };
  if (spec.kind === 'log') return <LogFrame {...props} />;
  if (spec.kind !== 'thing')
    return (
      own && (
        <WindowFrame {...frame} title={TITLES[spec.kind]}>
          <OwnBody {...props} own={own} spec={spec} />
        </WindowFrame>
      )
    );
  const shown = scene.view.get(spec.id);
  return (
    <WindowFrame
      {...frame}
      title={shown ? resourceName(shown) : 'Gone'}
      icon={shown && <ResourceIcon resource={shown} resources={scene.view} size={24} />}
    >
      {shown ? <ThingBody {...props} shown={shown} /> : <p>It is not in sight any more.</p>}
    </WindowFrame>
  );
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
      title={resourceName(shown)}
      icon={<ResourceIcon resource={shown} resources={scene.view} size={24} />}
      label="Selected"
      onClose={() => selection.select(null)}
      // It is kept: else it would go with the selection.
      onPopOut={() => {
        windows.show(kept);
        windows.popOut(keyOfWindow(kept), resourceName(shown));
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
