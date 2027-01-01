import { useEffect, useRef, useState, type RefObject } from 'react';
import { Link } from 'react-router';
import { useAuth } from '../auth/AuthProvider.tsx';
import { GameTimeReadout } from '../components/GameTimeReadout.tsx';
import type { MaterialPatterns } from '../components/materials.ts';
import { OwnControls } from '../game/control/OwnControls.tsx';
import { OwnViews, SpectatorViews } from '../game/control/OwnViews.tsx';
import { ActingContext } from '../game/control/ThingActs.tsx';
import { useOptions } from '../game/control/useOptions.ts';
import { useOwnActions } from '../game/control/useOwnActions.ts';
import { useOwnEntity } from '../game/control/useOwnEntity.ts';
import { StuckTurnNotice } from '../game/StuckTurnNotice.tsx';
import { ThreatsContext, useThreats } from '../game/threats.ts';
import type { AreaAnimation } from '../game/useAreaAnimation.ts';
import { HoverCard } from '../inspector/HoverCard.tsx';
import { parentOf } from '../inspector/Inspector.tsx';
import { useSelection, type Selection } from '../inspector/useSelection.ts';
import { AreaScreen } from '../layout/AreaScreen.tsx';
import { PageBar } from '../layout/PageBar.tsx';
import { KeysHeldNotice } from '../chat/KeysHeldNotice.tsx';
import { LogDock, useLogPlace, type LogPlace } from '../log/LogDock.tsx';
import type { LogPanelProps } from '../log/LogPanel.tsx';
import { useLogError, type LogStore } from '../log/logStore.ts';
import type { LogEntry } from '../log/types.ts';
import type { PlayerState, ReplayPlayer } from '../replay/player.ts';
import { ReplayControls } from '../replay/ReplayControls.tsx';
import type { ReplaySession, ReplayStatus } from '../replay/useReplaySession.ts';
import type { Resource, ResourceStore } from '../resources/cache.ts';
import type { Point } from '../resources/fields.ts';
import { resourceName } from '../resources/resourceName.ts';
import { areaListPath, gamePath } from '../resources/routeIds.ts';
import type { ConnectionStatus } from '../ws/subscriptionsClient.ts';
import { ShowWindow } from '../windows/ShowWindow.ts';
import { keyOfWindow, useWindows, type Windows } from '../windows/useWindows.ts';
import { AnimatedRoom } from './AnimatedRoom.tsx';
import type { AreaScene } from './areaScene.ts';
import { AreaWindows } from './AreaWindows.tsx';
import { GameResultPanel } from './GameResultPanel.tsx';
import { HeldPlace } from './HeldPlace.tsx';
import { StairsScreen } from './StairsScreen.tsx';
import { useAwaited } from './useAwaited.ts';
import type { Following } from './useFollowing.ts';
import { useGame } from './useGame.ts';
import { useGameOver } from './useGameOver.ts';

const STATUS_LABEL: Record<ConnectionStatus, string> = {
  connecting: 'Connecting…',
  live: 'Live',
  reconnecting: 'Reconnecting…',
  closed: 'Disconnected',
};

function AreaHeader({
  gameId,
  area,
  connection,
}: {
  gameId: string;
  area: Resource | undefined;
  connection: AreaConnection;
}) {
  const { status, lastError } = connection;
  return (
    <>
      <h1>{area ? resourceName(area) : 'Area'}</h1>
      <p>
        <Link to={gamePath(gameId)}>Back to game</Link> <Link to={areaListPath(gameId)}>Areas</Link>
      </p>
      <p className="connection" data-status={status} role="status">
        Connection: {STATUS_LABEL[status]}
        {lastError && <span className="form-error"> Last error: {lastError}</span>}
      </p>
    </>
  );
}

function ReplayLoading({
  status,
  onCancel,
}: {
  status: ReplayLoadingStatus;
  onCancel: () => void;
}) {
  return (
    <>
      <progress aria-label="Loading replay" max={Math.max(status.total, 1)} value={status.loaded} />{' '}
      <span role="status">
        Loading replay: {status.loaded} of {status.total} entries
      </span>{' '}
      <button type="button" onClick={onCancel}>
        Cancel
      </button>
    </>
  );
}

type ReplayLoadingStatus = Extract<ReplayStatus, { phase: 'loading' }>;

function ReplayStart({ session }: { session: ReplaySession }) {
  const { status } = session;
  return (
    <div className="replay-start">
      {status.phase === 'loading' ? (
        <ReplayLoading status={status} onCancel={session.cancel} />
      ) : (
        <button type="button" onClick={session.start}>
          Replay
        </button>
      )}
      {status.phase === 'error' && (
        <p className="form-error" role="alert">
          Replay: {status.message}
        </p>
      )}
    </div>
  );
}

interface ControlScene {
  gameId: string;
  scene: AreaScene;
  replaying: boolean;
  following: Following;
  animation: AreaAnimation;
  selection: Selection;
  windows: Windows;
}

/** The user's own entity here (live only: none in a replay), what it does, what it waits on, and how the game went once it is over. */
function useAreaControl(props: ControlScene) {
  const { gameId, scene, following, replaying, animation, selection, windows } = props;
  const found = useOwnEntity(scene.area, scene.view, following);
  const result = useGameOver(gameId, found);
  const own = replaying || result ? null : found;
  const options = useOptions(own?.entity, scene.now);
  const actions = useOwnActions(own, {
    ...{ area: scene.area, view: scene.view, options, settled: !animation.isBehind() },
    selectedId: selection.selectedId,
    onStash: (stash) => windows.show({ kind: 'stash', id: stash.id }),
    onSetOut: following.onSetOut,
  });
  const game = useGame(gameId);
  const materialPatterns = game?.materialPatterns as MaterialPatterns | undefined;
  const waiting = useAwaited(replaying || result ? undefined : scene.area, found, game);
  const ended = replaying ? null : result;
  return { own, options, actions, result: ended, waiting, materialPatterns };
}

type AreaControl = ReturnType<typeof useAreaControl>;

interface AreaControlsProps {
  control: AreaControl;
  scene: AreaScene;
  following: Following;
  selection: Selection;
}

/** The controls for the user's own entity, when they have one here, or how the game went once it is over. */
function AreaControls(props: AreaControlsProps & { windows: Windows }) {
  const { control, scene, selection, windows } = props;
  const { own, options, actions, result } = control;
  if (result) return <GameResultPanel result={result} />;
  return (
    <HeldPlace {...heldFor(props)} part="controls">
      {own && (
        <OwnControls
          {...{ own, options, actions }}
          {...{ view: scene.view, now: scene.now }}
          selectedId={selection.selectedId}
          onShow={() => windows.show({ kind: 'character' })}
        />
      )}
    </HeldPlace>
  );
}

/** A column keeps the room of what the user's own entity had there while it is on the stairs; never in a replay. */
function heldFor({ scene, following }: Pick<AreaControlsProps, 'scene' | 'following'>) {
  return { heights: following.heights, holding: scene.live && following.crossing !== null };
}

/** The windows of the user's own things, the chat, the next target, and the camera. */
function AreaViews(props: AreaControlsProps & { windows: Windows; log: LogPlace }) {
  const { control, scene, following, selection, windows, log } = props;
  const { own } = control;
  const held = heldFor(props);
  return (
    <HeldPlace {...held} part="views">
      {own ? (
        <OwnViews
          {...{ entity: own.entity, view: scene.view, windows, log }}
          selectedId={selection.selectedId}
          onSelect={selection.select}
          centred={following.followedId === own.entity.id}
          onCentre={() => following.follow(own.entity.id)}
        />
      ) : (
        !held.holding && <SpectatorViews windows={windows} />
      )}
    </HeldPlace>
  );
}

interface AreaRoomProps {
  gameId: string;
  scene: AreaScene;
  control: AreaControl;
  highlightId: string | null;
  replaying: boolean;
  loadError: string | null;
  selection: Selection;
  following: Following;
  animation: AreaAnimation;
  mapRef: RefObject<HTMLDivElement>;
}

/** The hovered entity's panel, from the truth (or the replay), next to its mark, and what a right click does there. */
function AreaHoverCard({
  scene,
  selection,
  control,
}: Pick<AreaRoomProps, 'scene' | 'selection' | 'control'>) {
  const { hover } = selection;
  const entity = hover ? scene.view.get(hover.id) : undefined;
  if (!hover || !entity) return null;
  const order =
    entity.resourceKind === 'entity' ? control.actions.orderFor(entity)?.words : undefined;
  return (
    <HoverCard
      {...{ entity, order }}
      anchor={hover.anchor}
      resources={scene.view}
      now={scene.now}
    />
  );
}

/** What the map does for the user's own entity: shows the way to where the pointer rests, and acts on a right click. */
function mapActs({ own, actions }: AreaControl) {
  if (own === null) return {};
  const { navigation, orderAt, give } = actions;
  return {
    ownId: own.entity.id,
    way: navigation.way,
    onRest(point: Point | null) {
      const order = point && orderAt(point);
      navigation.preview(order && 'goal' in order ? order.goal : null);
    },
    onAct: (point: Point) => give(orderAt(point)),
  };
}

/** The crossing the loading screen is up for: not in a replay, and not over what says why there is no arriving. */
function stairsCrossing({ following, replaying, loadError, control }: AreaRoomProps) {
  if (replaying || loadError || control.result) return null;
  return following.crossing?.shown ? following.crossing : null;
}

function AreaRoom(props: AreaRoomProps) {
  const crossing = stairsCrossing(props);
  const { scene, control, replaying, loadError, selection, following, animation } = props;
  const { waiting, materialPatterns } = control;
  return (
    <div className="area-room" data-replay={replaying ? 'true' : undefined} ref={props.mapRef}>
      {scene.area ? (
        <AnimatedRoom
          {...{ scene, animation, materialPatterns }}
          highlightId={props.highlightId}
          selectedId={selection.selectedId}
          followedId={following.followedId}
          followFraming={following.framing}
          onStopFollow={following.stop}
          onSelect={selection.select}
          onHover={selection.onHover}
          {...mapActs(control)}
        />
      ) : (
        !loadError && !crossing && <p>Loading area…</p>
      )}
      {crossing && <StairsScreen words={crossing.words} art={crossing.art} />}
      <AreaHoverCard {...{ scene, selection, control }} />
      <StuckTurnNotice gameId={props.gameId} waiting={waiting} view={scene.view} />
    </div>
  );
}

/**
 * Shows what a name in the log stands for: a mark of the map is selected; an item, which has none, opens its window,
 * and the stash it lies in is selected so that it is seen where.
 */
function showNamed(id: string, { view }: AreaScene, selection: Selection, windows: Windows) {
  if (view.get(id)?.resourceKind !== 'item') return selection.select(id);
  windows.show({ kind: 'thing', id });
  const holder = parentOf(id, view);
  if (holder?.prototype === 'stash') selection.select(holder.id);
}

/** What the log shows, wherever it is: the replay's entries while there is one. */
function useLogProps(props: AreaPageProps, selection: Selection, windows: Windows): LogPanelProps {
  const { logEntries, replay, scene } = props;
  const { user } = useAuth();
  const { player, state } = replay;
  return {
    entries: player === null ? logEntries : player.replay.entries,
    resources: scene.view,
    currentSeq: state !== null && state.index >= 0 ? state.seq : null,
    onSelect: player === null ? undefined : (seq) => player.seekSeq(seq),
    onSelectEntity: (id) => showNamed(id, scene, selection, windows),
    userId: user?.id,
  };
}

export interface AreaConnection {
  status: ConnectionStatus;
  lastError: string | null;
  loadError: string | null;
}

export interface AreaReplay {
  session: ReplaySession;
  player: ReplayPlayer | null;
  state: PlayerState | null;
}

interface AreaPageProps {
  gameId: string;
  scene: AreaScene;
  connection: AreaConnection;
  replay: AreaReplay;
  store: ResourceStore;
  logStore: LogStore;
  logEntries: readonly LogEntry[];
  following: Following;
  animation: AreaAnimation;
}

/** In the app's header: the area's name, connection, game time, and the way to its replay. */
function AreaBar({ gameId, scene, connection, replay }: AreaPageProps) {
  return (
    <PageBar>
      <AreaHeader gameId={gameId} area={scene.area} connection={connection} />
      {replay.state === null && <GameTimeReadout time={scene.area?.time} />}
      {connection.loadError && <p className="form-error">{connection.loadError}</p>}
      {replay.player === null && <ReplayStart session={replay.session} />}
    </PageBar>
  );
}

function ReplaySection({ replay }: { replay: AreaReplay }) {
  const { session, player, state } = replay;
  if (player === null || state === null) return null;
  return <ReplayControls player={player} state={state} onExit={session.exit} />;
}

/** Whether what the view holds of `id` is out of date; never in a replay. */
function staleCheck(store: ResourceStore, replaying: boolean) {
  return (id: string) => !replaying && store.isStale(id);
}

/** Esc ends one thing at a time: a walk or a rest, the window opened last, the selection. */
function useEscape({ actions }: AreaControl, selection: Selection, windows: Windows): void {
  const { navigation, resting } = actions;
  const latest = useRef<() => void>(() => {});
  latest.current = () => {
    const last = windows.open.filter((spec) => !windows.popupOf(keyOfWindow(spec))).at(-1);
    if (navigation.walking) navigation.go(null);
    else if (resting.resting) resting.set(false);
    else if (last) windows.close(keyOfWindow(last));
    else selection.select(null);
  };
  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (event.key === 'Escape' && !event.defaultPrevented) latest.current();
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, []);
}

/** What the columns and the map share: what is picked and pointed at, and the user's own entity. */
function useAreaPage(props: AreaPageProps) {
  const { gameId, scene, replay, store, following, animation } = props;
  const replaying = replay.state !== null;
  const [highlightId, setHighlightId] = useState<string | null>(null);
  const mapRef = useRef<HTMLDivElement>(null);
  const selection = useSelection(mapRef);
  const windows = useWindows();
  const own = { gameId, scene, following, replaying, animation, selection, windows };
  const control = useAreaControl(own);
  const threats = useThreats(scene.live ? control.own?.entity : undefined, scene.view);
  useEscape(control, selection, windows);
  const isStale = staleCheck(store, replaying);
  const log = { ...useLogProps(props, selection, windows), onHighlight: setHighlightId };
  const logPlace = useLogPlace(windows);
  return {
    threats,
    replaying,
    highlightId,
    mapRef,
    selection,
    windows,
    control,
    isStale,
    log,
    logPlace,
  };
}

type Page = ReturnType<typeof useAreaPage>;

function LeftColumn({ page, ...props }: AreaPageProps & { page: Page }) {
  const { scene, following, replay, logStore } = props;
  const { selection, windows, control, log, logPlace } = page;
  const logError = useLogError(logStore);
  return (
    <>
      <ReplaySection replay={replay} />
      <AreaControls {...{ control, scene, following, selection, windows }} />
      <LogDock place={logPlace} log={log} error={logError} />
      <KeysHeldNotice />
    </>
  );
}

function RightColumn({ page, ...props }: AreaPageProps & { page: Page }) {
  const { gameId, scene, following } = props;
  const { control, logPlace, ...rest } = page;
  const { selection, windows, isStale, log } = rest;
  const { own, options, actions } = control;
  const { actsFor, give, action } = actions;
  const shared = { scene, following, selection, windows };
  return (
    <>
      <AreaViews {...shared} control={control} log={logPlace} />
      <ActingContext.Provider value={{ actsFor, give, ready: action.ready }}>
        <AreaWindows
          {...shared}
          {...{ gameId, own, options, isStale, log, logPlace }}
          means={actions.means}
        />
      </ActingContext.Provider>
    </>
  );
}

/** An area, watched or played: what the user does on the left, what they look at on the right, the map between. */
export function AreaPage(props: AreaPageProps) {
  const { gameId, scene, following, animation, connection } = props;
  const page = useAreaPage(props);
  return (
    <ShowWindow.Provider value={page.windows.show}>
      <ThreatsContext.Provider value={page.threats}>
        <AreaBar {...props} />
        <AreaScreen
          left={<LeftColumn {...props} page={page} />}
          map={
            <AreaRoom
              {...{ ...page, gameId, scene, following, animation }}
              loadError={connection.loadError}
            />
          }
          right={<RightColumn {...props} page={page} />}
        />
      </ThreatsContext.Provider>
    </ShowWindow.Provider>
  );
}
