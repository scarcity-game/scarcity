import { useEffect, useRef, useState, type MutableRefObject } from 'react';
import { AreaPage, type AreaConnection, type AreaReplay } from './AreaPage.tsx';
import { useParams } from 'react-router';
import { useFollowing } from './useFollowing.ts';
import { errorMessage, isAbortError } from '../api/client.ts';
import { chatHandlers, useChatSession } from '../chat/chatLive.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { SpriteClockContext, useOwnedSpriteClock } from '../sprites/clock.ts';
import { SpriteSheets } from '../sprites/Sprite.tsx';
import { useAreaAnimation, type AreaAnimation } from '../game/useAreaAnimation.ts';
import { areaScene } from './areaScene.ts';
import type { LogEntry } from '../log/types.ts';
import { fetchLogPage } from '../log/logApi.ts';
import { LogStore, useLogEntries } from '../log/logStore.ts';
import { ResourceStore, useResources } from '../resources/cache.ts';
import { segmentToId } from '../resources/routeIds.ts';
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
import { NotFoundView } from './NotFoundView.tsx';
import { useOptionalReplayState, type PlayerState } from '../replay/player.ts';
import { useReplaySession } from '../replay/useReplaySession.ts';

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
    ...chatHandlers,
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
  useChatSession(gameId);
  const connection = useAreaConnection({ areaId, store, logStore, animation });
  const replay = useAreaReplay(authRequest, areaId);
  const following = useFollowing({ resources, areaId, gameId });
  useAnimateNewEntries(logEntries, { store, logStore }, animation);

  const scene = areaScene(areaId, resources, replay);
  const clock = useAreaSpriteClock(replay.state);

  return (
    <SpriteClockContext.Provider value={clock}>
      <SpriteSheets />
      <AreaPage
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
