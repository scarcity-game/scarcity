package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.JdbcResourceStore;
import com.pessimisticit.scarcity.resourcemodel.PostgresChangePublisher;
import com.pessimisticit.scarcity.resourcemodel.PostgresChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One Postgres (prod's version) with services/world's migrations, shared by
 * every test; each test seeds its own area, so tests don't see each other.
 * Batches are received the way subscriptions receives them: LISTEN, after commit.
 */
abstract class DbTest {

    static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    static final Instant T0 = Instant.parse("2026-11-14T12:00:00Z");

    /** Data in memory and no durability: a throwaway database shouldn't wait on the runner's disk. */
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.6"))
            .withTmpFs(Map.of("/var/lib/postgresql", "rw"))
            .withCommand("postgres", "-c", "fsync=off", "-c", "synchronous_commit=off", "-c", "full_page_writes=off");
    static final HikariDataSource DATA_SOURCE;
    static final JdbcTemplate JDBC;
    static final Map<String, List<ChangeBatch>> BATCHES = new ConcurrentHashMap<>();

    static {
        POSTGRES.start();
        DATA_SOURCE = new HikariDataSource();
        DATA_SOURCE.setJdbcUrl(POSTGRES.getJdbcUrl());
        DATA_SOURCE.setUsername(POSTGRES.getUsername());
        DATA_SOURCE.setPassword(POSTGRES.getPassword());
        Path migrations = Path.of("../../libs/world-db/src/main/resources/db/world").toAbsolutePath().normalize();
        Flyway.configure().dataSource(DATA_SOURCE).locations("filesystem:" + migrations).load().migrate();
        JDBC = new JdbcTemplate(DATA_SOURCE);
    }

    private static boolean listening;
    private static PostgresChangeSubscriber subscriber;

    /**
     * Starts the one LISTEN connection. Not in the static initialiser: the
     * listener thread runs this class's lambdas, which wait for it to finish.
     */
    @BeforeAll
    static synchronized void listen() throws InterruptedException {
        if (listening) {
            return;
        }
        subscriber = new PostgresChangeSubscriber(() -> DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
        subscriber.addListener(batch ->
                BATCHES.computeIfAbsent(batch.area(), _ -> new CopyOnWriteArrayList<>()).add(batch));
        subscriber.start();
        if (!subscriber.awaitListening(Duration.ofSeconds(10))) {
            throw new IllegalStateException("the subscriber is not listening");
        }
        listening = true;
    }

    final TransactionTemplate tx;
    final ResourceStore resourceStore;
    final AreaLock areaLock;
    final AreaRepository areaRepository;
    final AreaLogReader areaLogReader;

    DbTest() {
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(DATA_SOURCE));
        this.resourceStore = new JdbcResourceStore(JDBC);
        this.areaLock = new AreaLock(JDBC, LogSettings.defaults());
        this.areaRepository = new AreaRepository(resourceStore, new PostgresChangePublisher(JDBC), JDBC,
            LogSettings.defaults());
        this.areaLogReader = new AreaLogReader(JDBC);
    }

    /** What the service will do for one intent (#112), in one transaction. */
    AdvanceResult advance(String areaId, Intent intent, RandomGenerator rng, Instant now) {
        return tx.execute(_ -> {
            AreaHead head = areaLock.begin(areaId, now);
            AreaSnapshot snapshot = areaRepository.load(areaId);
            AdvanceResult result = new Engine(Combat.standard()).advance(snapshot, intent, rng, head.nextSeq());
            areaRepository.commit(head, snapshot, result, TRACEPARENT);
            return result;
        });
    }

    /** Receives {@code areaId}'s batches from now on (an area's batches come on its own channel). */
    static void listenTo(String areaId) throws Exception {
        listen();
        subscriber.listen(areaId).get(10, TimeUnit.SECONDS);
    }

    /** The area's batches once {@code count} have arrived (fails after 10 s). */
    static List<ChangeBatch> batches(String areaId, int count) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (received(areaId).size() < count && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        return received(areaId);
    }

    static List<ChangeBatch> received(String areaId) {
        return List.copyOf(BATCHES.getOrDefault(areaId, List.of()));
    }
}
