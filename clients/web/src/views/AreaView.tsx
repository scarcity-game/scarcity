import { useEffect, useRef, useState, type MutableRefObject, type RefObject } from 'react';
import { AreaScreen } from '../layout/AreaScreen.tsx';
import { HoverCard } from '../inspector/HoverCard.tsx';
import { Inspector } from '../inspector/Inspector.tsx';
import { useSelection, type Selection } from '../inspector/useSelection.ts';
import { Link, useParams } from 'react-router';
import { GameResultPanel } from './GameResultPanel.tsx';
import type { EndedGame } from './gameFacts.ts';
import { useGameOver } from './useGameOver.ts';
import { useFollowing, type Following } from './useFollowing.ts';
import { errorMessage, isAbortError } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { Option } from '../api/options.ts';
import { ControlHud } from '../game/control/ControlHud.tsx';
import { useOwnEntity } from '../game/control/useOwnEntity.ts';
import { useNavigation, type Navigation } from '../game/control/useNavigation.ts';
import { useOptions } from '../game/control/useOptions.ts';
import { StuckTurnNotice } from '../game/StuckTurnNotice.tsx';
import { ownEntity, type OwnEntity } from '../game/turn.ts';
import type { MaterialPatterns } from '../components/materials.ts';
import { GameTimeReadout } from '../components/GameTimeReadout.tsx';
import { SpriteClockContext, useOwnedSpriteClock } from '../sprites/clock.ts';
import { SpriteSheets } from '../sprites/Sprite.tsx';
import { useAreaAnimation, type AreaAnimation } from '../game/useAreaAnimation.ts';
import { AnimatedRoom } from './AnimatedRoom.tsx';
import { areaScene, type AreaScene } from './areaScene.ts';
import type { LogEntry } from '../log/types.ts';
import { LogPanel } from '../log/LogPanel.tsx';
import { fetchLogPage } from '../log/logApi.ts';
import { LogStore, useLogEntries, useLogError } from '../log/logStore.ts';
import { ResourceStore, useResources, type Resource } from '../resources/cache.ts';
import { areaListPath, gamePath, segmentToId } from '../resources/routeIds.ts';
import { AreaSync, type AreaApi } from '../resources/sync.ts';
import {
  getResource,
  getResourcesById,
  getVersions,
  listAllChildren,
  type Request,
} from '../resources/worldApi.ts';
import {
  SubscriptionsClient,
  areaSocketUrl,
  type ConnectionStatus,
  type SubscriptionsHandlers,
} from '../ws/subscriptionsClient.ts';
import { useAwaited } from './useAwaited.ts';
import { useGame } from './useGame.ts';
import { resourceName } from '../resources/resourceName.ts';
import { NotFoundView } from './NotFoundView.tsx';
import { ReplayControls } from '../replay/ReplayControls.tsx';
import { useOptionalReplayState, type PlayerState, type ReplayPlayer } from '../replay/player.ts';
import {
  useReplaySession,
  type ReplaySession,
  type ReplayStatus,
} from '../replay/useReplaySession.ts';

const STATUS_LABEL: Record<ConnectionStatus, string> = {
  connecting: 'Connecting…',
  live: 'Live',
  reconnecting: 'Reconnecting…',
  closed: 'Disconnected',
};

export function AreaView() {
  const params = useParams();
  const gameId = segmentToId('game', params.gameId);
  const areaId = segmentToId('area', params.areaId);
  if (gameId === null || areaId === null) return <NotFoundView />;
  return <AreaLoaded gameId={gameId} areaId={areaId} />;
}

/** A ref that always holds the value of the latest render. */
function useLatest<T>(value: T): MutableRefObject<T> {
  const ref = useRef(value);
  ref.current = value;
  return ref;
}

interface AreaConnection {
  status: ConnectionStatus;
  lastError: string | null;
  loadError: string | null;
}

/** Values the socket's handlers read as of the latest render. */
interface Latest {
  animation: AreaAnimation;
}

interface SocketContext {
  areaId: string;
  sync: AreaSync;
  store: ResourceStore;
  logStore: LogStore;
  latest: { current: Latest };
  setStatus: (status: ConnectionStatus) => void;
  setLastError: (message: string | null) => void;
}

function socketHandlers(context: SocketContext): SubscriptionsHandlers {
  return {
    onStatus: (status, err) => {
      context.logStore.setLive(status === 'live');
      context.setStatus(status);
      context.setLastError(err);
    },
    onChecksum: (area, checksum, logSeq) => {
      if (area !== context.areaId) return;
      context.sync.handleChecksum(checksum, logSeq);
      if (logSeq !== undefined) context.logStore.notifyLogSeq(logSeq);
    },
    onChanges: (area, batch) => {
      if (area !== context.areaId) return;
      // Keep the state before this advance up until its log entries arrive (they are animated).
      if (batch.logSeq !== undefined) {
        context.latest.current.animation.hold(context.store.getSnapshot(), batch.logSeq);
      }
      context.sync.handleChanges(batch);
      if (batch.logSeq !== undefined) context.logStore.notifyLogSeq(batch.logSeq);
    },
    onReload: (area, logSeq) => {
      if (area !== context.areaId) return;
      void context.sync.handleReload(logSeq);
      if (logSeq !== undefined) context.logStore.notifyLogSeq(logSeq);
    },
    onError: (message) => context.setLastError(message),
  };
}

/** What requests of the connection use: the session's `authRequest`, and the signal that ends them. */
interface Io {
  authRequest: Request;
  signal: AbortSignal;
}

function createSync(
  areaId: string,
  store: ResourceStore,
  io: Io,
  setLoadError: (message: string) => void,
): AreaSync {
  const { authRequest, signal } = io;
  const api: AreaApi = {
    get: (id, cachedVersion) => getResource(authRequest, id, { cachedVersion, signal }),
    byId: (ids) => getResourcesById(authRequest, ids, signal),
    children: (id) => listAllChildren(authRequest, id, signal),
    versions: (id) => getVersions(authRequest, id, signal),
  };
  return new AreaSync(areaId, store, api, setLoadError);
}

function reportLoadError(load: Promise<void>, setLoadError: (message: string) => void): void {
  load.catch((err) => {
    if (!isAbortError(err)) setLoadError(errorMessage(err));
  });
}

function useSocketState() {
  const [status, setStatus] = useState<ConnectionStatus>('connecting');
  const [lastError, setLastError] = useState<string | null>(null);
  return { status, lastError, setStatus, setLastError };
}

interface AreaSources {
  areaId: string;
  store: ResourceStore;
  logStore: LogStore;
  animation: AreaAnimation;
}

/** Loads the area into `store`, and keeps it and `logStore` current over the subscriptions socket. */
function useAreaConnection({ areaId, store, logStore, animation }: AreaSources): AreaConnection {
  const { authRequest, socketAuth } = useAuth();
  const latest = useLatest({ animation });
  const { status, lastError, setStatus, setLastError } = useSocketState();
  const [loadError, setLoadError] = useState<string | null>(null);

  useEffect(() => {
    store.clear();
    setLoadError(null);
    const controller = new AbortController();
    const io = { authRequest, signal: controller.signal };
    const sync = createSync(areaId, store, io, setLoadError);
    const client = new SubscriptionsClient({
      url: areaSocketUrl(areaId),
      ...socketAuth,
      handlers: socketHandlers({ areaId, sync, store, logStore, latest, setStatus, setLastError }),
    });

    reportLoadError(sync.load(), setLoadError);

    client.subscribe(areaId);
    client.start();
    return () => {
      controller.abort();
      sync.close();
      client.unsubscribe(areaId);
      client.stop();
    };
  }, [authRequest, socketAuth, areaId, store, logStore, latest, setStatus, setLastError]);

  return { status, lastError, loadError };
}

/** The log store of the area; the log is read only while the view is open. */
function useAreaLogStore(authRequest: Request, areaId: string): LogStore {
  const authRequestRef = useLatest(authRequest);
  const areaIdRef = useLatest(areaId);
  const [logStore] = useState(
    () =>
      new LogStore(
        (after, limit, signal) =>
          fetchLogPage(authRequestRef.current, areaIdRef.current, { after, limit }, signal),
        { pollMs: 5000 },
      ),
  );
  // It follows logSeq while the socket is live and polls otherwise.
  useEffect(() => {
    logStore.clear();
    logStore.start();
    return () => logStore.stop();
  }, [logStore, areaId]);
  return logStore;
}

// The log entries that arrived are animated on top of the state before them; a finished read with
// none for the announced change ends the wait for them.
function useAnimateNewEntries(
  logEntries: readonly LogEntry[],
  sources: Pick<AreaSources, 'store' | 'logStore'>,
  animation: AreaAnimation,
) {
  const { store, logStore } = sources;
  const animationRef = useLatest(animation);
  useEffect(() => {
    animationRef.current.follow(logEntries, store.getSnapshot());
  }, [logEntries, store, animationRef]);
  useEffect(
    () =>
      logStore.onRead((seq) =>
        animationRef.current.readTo(seq, logStore.getSnapshot(), store.getSnapshot()),
      ),
    [logStore, store, animationRef],
  );
}

interface AreaReplay {
  session: ReplaySession;
  player: ReplayPlayer | null;
  state: PlayerState | null;
}

function useAreaReplay(authRequest: Request, areaId: string): AreaReplay {
  const authRequestRef = useLatest(authRequest);
  const areaIdRef = useLatest(areaId);
  const session = useReplaySession((after, limit, kind, signal) =>
    fetchLogPage(authRequestRef.current, areaIdRef.current, { after, limit, kind }, signal),
  );
  const player = session.status.phase === 'active' ? session.status.player : null;
  const state = useOptionalReplayState(player);
  return { session, player, state };
}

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

function ReplaySection({ replay }: { replay: AreaReplay }) {
  const { session, player, state } = replay;
  if (player === null) return <ReplayStart session={session} />;
  if (state === null) return null;
  return <ReplayControls player={player} state={state} onExit={session.exit} />;
}

interface AreaRoomProps {
  gameId: string;
  scene: AreaScene;
  highlightId: string | null;
  replaying: boolean;
  loadError: string | null;
  selection: Selection;
  following: Following;
  animation: AreaAnimation;
  mapRef: RefObject<HTMLDivElement>;
}

/** The user's own entity here (live only: none in a replay), how it moves, what it waits on, and how the game went once it is over. */
function useAreaControl({ gameId, scene, following, replaying, animation }: AreaRoomProps) {
  const found = useOwnEntity(scene.area, scene.view, following);
  const own = replaying ? null : found;
  const options = useOptions(own?.entity, scene.now);
  const navigation = useNavigation(own, { ...scene, options, settled: !animation.isBusy() });
  const result = useGameOver(gameId, found);
  const game = useGame(gameId);
  const materialPatterns = game?.materialPatterns as MaterialPatterns | undefined;
  const waiting = useAwaited(replaying || result ? undefined : scene.area, found, game);
  const ended = replaying ? null : result;
  return { own, options, navigation, result: ended, waiting, materialPatterns };
}

interface AreaControlsProps {
  own: OwnEntity | null;
  options: readonly Option[];
  result: EndedGame | null;
  navigation: Navigation;
  scene: AreaRoomProps['scene'];
  following: Following;
  selection: Selection;
}

/** Under the map: the controls for the user's own entity, when they have one here, or how the game went once it is over. */
function AreaControls(props: AreaControlsProps) {
  const { own, options, result, navigation, scene, following, selection } = props;
  if (result) return <GameResultPanel result={result} />;
  if (own === null) return null;
  const id = own.entity.id;
  return (
    <ControlHud
      own={own}
      view={scene.view}
      options={options}
      now={scene.now}
      centred={following.followedId === id}
      onCentre={() => following.follow(id)}
      navigation={navigation}
      selectedId={selection.selectedId}
      onSelect={selection.select}
    />
  );
}

/** The hovered entity's panel, from the truth (or the replay), next to its mark. */
function AreaHoverCard({ scene, selection }: Pick<AreaRoomProps, 'scene' | 'selection'>) {
  const { hover } = selection;
  const entity = hover ? scene.view.get(hover.id) : undefined;
  if (!hover || !entity) return null;
  return <HoverCard entity={entity} anchor={hover.anchor} resources={scene.view} now={scene.now} />;
}

function AreaRoom(props: AreaRoomProps) {
  const { scene, highlightId, replaying, loadError, selection, following, animation } = props;
  const { own, options, navigation, result, waiting, materialPatterns } = useAreaControl(props);
  return (
    <div className="area-room" data-replay={replaying ? 'true' : undefined} ref={props.mapRef}>
      {scene.area ? (
        <AnimatedRoom
          {...{ scene, animation, materialPatterns }}
          highlightId={highlightId}
          selectedId={selection.selectedId}
          followedId={following.followedId}
          followFraming={following.framing}
          onStopFollow={following.stop}
          onSelect={selection.select}
          onHover={selection.onHover}
          navigation={navigation.overlay}
          ownId={own?.entity.id}
        />
      ) : (
        !loadError && <p>Loading area…</p>
      )}
      <AreaHoverCard scene={scene} selection={selection} />
      <StuckTurnNotice gameId={props.gameId} waiting={waiting} view={scene.view} />
      <AreaControls {...{ own, options, result, navigation, scene, following, selection }} />
    </div>
  );
}

interface LogSectionProps {
  logStore: LogStore;
  logEntries: readonly LogEntry[];
  replay: AreaReplay;
  view: ReadonlyMap<string, Resource>;
  onHighlight: (entityId: string | null) => void;
  onSelectEntity: (entityId: string) => void;
}

function LogSection(props: LogSectionProps) {
  const { logStore, logEntries, replay, view, onHighlight, onSelectEntity } = props;
  const logError = useLogError(logStore);
  const { user } = useAuth();
  const { player, state } = replay;
  return (
    <div className="area-log">
      <h2>Messages</h2>
      {logError && <p className="form-error">Messages: {logError}</p>}
      <LogPanel
        entries={player !== null ? player.replay.entries : logEntries}
        resources={view}
        onHighlight={onHighlight}
        currentSeq={state !== null && state.index >= 0 ? state.seq : null}
        onSelect={player !== null ? (seq) => player.seekSeq(seq) : undefined}
        onSelectEntity={onSelectEntity}
        userId={user?.id}
      />
    </div>
  );
}

interface AreaLayoutProps {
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

function AreaInspector({
  gameId,
  scene,
  selection,
  following,
  isStale,
}: {
  gameId: string;
  scene: AreaScene;
  selection: Selection;
  following: Following;
  isStale: (id: string) => boolean;
}) {
  const { selectedId, select } = selection;
  const { user } = useAuth();
  const own = user === null ? null : ownEntity(scene.area, scene.view, user.id);
  return (
    <Inspector
      gameId={gameId}
      selected={selectedId === null ? undefined : scene.view.get(selectedId)}
      area={scene.area}
      resources={scene.view}
      onSelect={select}
      isStale={isStale}
      following={own === null ? following : undefined}
      {...{ live: scene.live, own: own?.entity }}
      now={scene.now}
    />
  );
}

/** The slim header: name, connection, game time and the replay controls. */
function AreaBar({
  gameId,
  scene,
  connection,
  replay,
}: Omit<AreaLayoutProps, 'store' | 'logStore' | 'logEntries' | 'following' | 'animation'>) {
  return (
    <>
      <AreaHeader gameId={gameId} area={scene.area} connection={connection} />
      {replay.state === null && <GameTimeReadout time={scene.area?.time} />}
      {connection.loadError && <p className="form-error">{connection.loadError}</p>}
      <ReplaySection replay={replay} />
    </>
  );
}

/** Whether what the view holds of `id` is out of date; never in a replay. */
function staleCheck(store: ResourceStore, replaying: boolean) {
  return (id: string) => !replaying && store.isStale(id);
}

function AreaLayout(props: AreaLayoutProps) {
  const { scene, connection, replay, store, logStore, logEntries, following, animation } = props;
  const logProps = { logStore, logEntries, replay, view: scene.view };
  const [highlightId, setHighlightId] = useState<string | null>(null);
  const mapRef = useRef<HTMLDivElement>(null);
  const selection = useSelection(mapRef);
  const replaying = replay.state !== null;
  const isStale = staleCheck(store, replaying);
  return (
    <AreaScreen
      header={<AreaBar {...props} />}
      map={
        <AreaRoom
          gameId={props.gameId}
          scene={scene}
          highlightId={highlightId}
          replaying={replaying}
          loadError={connection.loadError}
          selection={selection}
          {...{ following, animation, mapRef }}
        />
      }
      side={<AreaInspector {...{ gameId: props.gameId, scene, selection, following, isStale }} />}
      log={
        <LogSection {...logProps} onHighlight={setHighlightId} onSelectEntity={selection.select} />
      }
    />
  );
}

/** The sprites' clock: running live, and in a replay while it plays, at the replay's speed. */
function useAreaSpriteClock(replayState: PlayerState | null) {
  return useOwnedSpriteClock({
    running: replayState === null || replayState.playing,
    rate: replayState?.speed ?? 1,
  });
}

function AreaLoaded({ gameId, areaId }: { gameId: string; areaId: string }) {
  const { authRequest } = useAuth();
  const [store] = useState(() => new ResourceStore());
  const resources = useResources(store);
  const logStore = useAreaLogStore(authRequest, areaId);
  const logEntries = useLogEntries(logStore);
  const animation = useAreaAnimation(areaId);
  const connection = useAreaConnection({ areaId, store, logStore, animation });
  const replay = useAreaReplay(authRequest, areaId);
  const following = useFollowing({ resources, areaId, gameId });
  useAnimateNewEntries(logEntries, { store, logStore }, animation);

  const scene = areaScene(areaId, resources, replay);
  const clock = useAreaSpriteClock(replay.state);

  return (
    <SpriteClockContext.Provider value={clock}>
      <SpriteSheets />
      <AreaLayout
        key={areaId}
        gameId={gameId}
        scene={scene}
        connection={connection}
        replay={replay}
        store={store}
        {...{ logStore, logEntries, following, animation }}
      />
    </SpriteClockContext.Provider>
  );
}
