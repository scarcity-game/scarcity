package com.pessimisticit.scarcity.resourcemodel;

import java.sql.Connection;
import java.sql.SQLClientInfoException;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * LISTENs over its own connection, polled on a daemon thread, on each area's channel ({@link Channel#ofArea})
 * while that area is {@link #listen}ed to, and on each named channel {@link #subscribe}d to. The wanted channels
 * are counted under one lock;
 * the poll thread brings the connection's LISTENs in line with them every
 * {@value #POLL_MS} ms, and on a reconnect issues them all again. A dropped connection is reopened with
 * exponential backoff (250 ms to 10 s). Notifications sent while disconnected are lost (NOTIFY is not
 * durable); consumers recover through the version checks.
 */
public class PostgresChangeSubscriber implements ChangeSubscriber {

    private static final Logger LOG = LoggerFactory.getLogger(PostgresChangeSubscriber.class);
    /** application_name of the LISTEN connection, visible in pg_stat_activity. */
    public static final String APPLICATION_NAME = "resource-changes-listener";
    private static final int POLL_MS = 50;
    private static final long KEEPALIVE_NANOS = Duration.ofSeconds(10).toNanos();

    private final ListenConnectionFactory listenConnectionFactory;
    private final List<ChangeListener> listeners;
    /** Named channel's name to who gets its payloads. */
    private final Map<String, List<PayloadListener>> rawListeners;
    /** Guards {@link #wanted}, {@link #active} and {@link #waiting}. */
    private final Object lock;
    /** Channel to how many {@link #listen}s and {@link #subscribe}s want it. */
    private final Map<Channel, Integer> wanted;
    /** Channels LISTENed on the current connection. */
    private final Set<Channel> active;
    /** Futures of {@link #listen} calls whose channel isn't active yet. */
    private final Map<Channel, List<CompletableFuture<Void>>> waiting;
    private volatile boolean running;
    private volatile boolean listening;
    private volatile Thread thread;
    private volatile Connection connection;

    public PostgresChangeSubscriber(ListenConnectionFactory listenConnectionFactory) {
        this.listeners = new CopyOnWriteArrayList<>();
        this.rawListeners = new ConcurrentHashMap<>();
        this.lock = new Object();
        this.wanted = new HashMap<>();
        this.active = new HashSet<>();
        this.waiting = new HashMap<>();
        this.listenConnectionFactory = listenConnectionFactory;
    }

    @Override
    public void addListener(ChangeListener listener) {
        listeners.add(listener);
    }

    @Override
    public CompletableFuture<Void> listen(String areaId) {
        return want(Channel.ofArea(areaId));
    }

    @Override
    public CompletableFuture<Void> subscribe(Channel channel, PayloadListener listener) {
        if (channel.ofAnArea()) {
            throw new IllegalArgumentException("an area's channel carries batches: " + channel.name());
        }
        rawListeners.computeIfAbsent(channel.name(), name -> new CopyOnWriteArrayList<>()).add(listener);
        return want(channel);
    }

    private CompletableFuture<Void> want(Channel channel) {
        synchronized (lock) {
            wanted.merge(channel, 1, Integer::sum);
            if (active.contains(channel)) {
                return CompletableFuture.completedFuture(null);
            }
            CompletableFuture<Void> future = new CompletableFuture<>();
            waiting.computeIfAbsent(channel, channelKey -> new ArrayList<>()).add(future);
            return future;
        }
    }

    @Override
    public void unlisten(String areaId) {
        Channel channel = Channel.ofArea(areaId);
        synchronized (lock) {
            wanted.computeIfPresent(channel, (channelKey, count) -> count > 1 ? count - 1 : null);
        }
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        thread = Thread.ofPlatform().daemon().name("resource-changes-listener").start(this::run);
    }

    @Override
    public synchronized void stop() {
        running = false;
        listening = false;
        Thread threadToInterrupt = thread;
        thread = null;
        closeQuietly();
        if (threadToInterrupt != null) {
            threadToInterrupt.interrupt();
            try {
                threadToInterrupt.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** True while a connection is open and LISTEN has been issued. */
    @Override
    public boolean isListening() {
        return listening;
    }

    @Override
    public boolean awaitListening(Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!listening && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        return listening;
    }

    /** The channels LISTENed on the current connection; for tests. */
    Set<Channel> activeChannels() {
        synchronized (lock) {
            return Set.copyOf(active);
        }
    }

    private void run() {
        long backoff = 250;
        while (running) {
            try (Connection opened = listenConnectionFactory.open()) {
                listenOn(opened);
                backoff = 250;
                poll(opened);
            } catch (Exception e) {
                if (running) {
                    LOG.warn("resource-changes listener connection lost ({}); retrying in {} ms", e.toString(),
                            backoff);
                }
            } finally {
                listening = false;
                synchronized (lock) {
                    active.clear();
                }
                connection = null;
            }
            if (!running) {
                return;
            }
            try {
                Thread.sleep(backoff);
            } catch (InterruptedException e) {
                return;
            }
            backoff = Math.min(backoff * 2, 10_000);
        }
    }

    /** Sets up a fresh connection; {@link #stop} closes it under the poll thread. */
    private void listenOn(Connection conn) throws SQLException {
        connection = conn;
        conn.setAutoCommit(true);
        try {
            conn.setClientInfo("ApplicationName", APPLICATION_NAME);
        } catch (SQLClientInfoException e) {
            LOG.debug("could not set application_name", e);
        }
        reconcile(conn);
        listening = true;
        LOG.info("listening");
    }

    private void poll(Connection conn) throws SQLException {
        PGConnection pg = conn.unwrap(PGConnection.class);
        long lastCheck = System.nanoTime();
        while (running) {
            reconcile(conn);
            PGNotification[] ns = pg.getNotifications(POLL_MS);
            if (ns != null) {
                for (PGNotification n : ns) {
                    dispatch(n.getName(), n.getParameter());
                }
            }
            if (System.nanoTime() - lastCheck > KEEPALIVE_NANOS) {
                try (Statement s = conn.createStatement()) {
                    s.execute("SELECT 1");
                }
                lastCheck = System.nanoTime();
            }
        }
    }

    /** LISTENs to each wanted channel not yet active and UNLISTENs each active one no longer wanted. */
    private void reconcile(Connection connection) throws SQLException {
        Set<Channel> add = new HashSet<>();
        Set<Channel> drop = new HashSet<>();
        synchronized (lock) {
            for (Channel ch : wanted.keySet()) {
                if (!active.contains(ch)) {
                    add.add(ch);
                }
            }
            for (Channel ch : active) {
                if (!wanted.containsKey(ch)) {
                    drop.add(ch);
                }
            }
        }
        for (Channel ch : drop) {
            // Out of active before the UNLISTEN, so a listen() meanwhile waits for the next round's LISTEN.
            synchronized (lock) {
                if (wanted.containsKey(ch)) {
                    continue;
                }
                active.remove(ch);
            }
            execute(connection, "UNLISTEN", ch);
        }
        for (Channel ch : add) {
            execute(connection, "LISTEN", ch);
            activated(ch);
        }
    }

    /**
     * {@code channel} is LISTENed: completes its waiting futures (or, if no longer wanted, the next round drops it).
     */
    private void activated(Channel channel) {
        List<CompletableFuture<Void>> done;
        synchronized (lock) {
            active.add(channel);
            done = waiting.remove(channel);
        }
        if (done != null) {
            done.forEach(future -> future.complete(null));
        }
    }

    private static void execute(Connection connection, String verb, Channel channel) throws SQLException {
        try (Statement s = connection.createStatement()) {
            s.execute(verb + " \"" + channel.name() + "\"");
        }
    }

    private void dispatch(String channelName, String payload) {
        List<PayloadListener> raw = rawListeners.get(channelName);
        if (raw == null) {
            dispatchBatch(payload);
        } else {
            raw.forEach(listener -> guarded(() -> listener.onPayload(payload)));
        }
    }

    private void dispatchBatch(String payload) {
        ChangeBatch batch;
        try {
            batch = Json.MAPPER.readValue(payload, ChangeBatch.class);
        } catch (Exception e) {
            LOG.warn("undecodable batch ignored: {}", e.toString());
            return;
        }
        listeners.forEach(listener -> guarded(() -> listener.onBatch(batch)));
    }

    /** One listener's failure stops neither the others nor the poll thread. */
    private static void guarded(Runnable call) {
        try {
            call.run();
        } catch (Throwable e) {
            LOG.warn("change listener threw", e);
        }
    }

    private void closeQuietly() {
        Connection open = connection;
        connection = null;
        try (open) {
            // closing is all there is to do
        } catch (SQLException ignored) {
            // already dead
        }
    }
}
