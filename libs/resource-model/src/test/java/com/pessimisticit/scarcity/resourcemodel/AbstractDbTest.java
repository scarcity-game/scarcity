package com.pessimisticit.scarcity.resourcemodel;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** One real Postgres (same version as prod) and one Spring context shared by all DB tests. */
@SpringBootTest(classes = TestApp.class, properties = {
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:db/resource-model/resources.sql",
        "scarcity.resource-changes.listen=true"})
@AutoConfigureMockMvc
abstract class AbstractDbTest {

    /** Data in memory and no durability: a throwaway database shouldn't wait on the runner's disk. */
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.6"))
            .withTmpFs(Map.of("/var/lib/postgresql", "rw"))
            .withCommand("postgres", "-c", "fsync=off", "-c", "synchronous_commit=off", "-c", "full_page_writes=off");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    ResourceStore store;
    @Autowired
    ChangePublisher publisher;
    @Autowired
    ChangeSubscriber subscriber;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate tx;

    /**
     * A new resource of {@code kind} with a fresh id and one value that tells it from the others:
     * a game's name, an area's time (its name otherwise), an entity's hp (its name otherwise), an
     * item's mass (1 g otherwise), a cell's clearance (0.5 m otherwise).
     */
    static Resource resource(ResourceKind kind, Object value) {
        Resource resource = switch (kind) {
            case GAME -> new Game(String.valueOf(value));
            case AREA -> new Area(String.valueOf(value), value instanceof Number number ? number.doubleValue() : 0.0);
            case ENTITY -> {
                Entity mob = physical(new Mob("test", String.valueOf(value)));
                yield value instanceof Number number ? mob.withDamageable(true).withHp(number.doubleValue()) : mob;
            }
            case ITEM -> new ItemTemplate("rubble").of(value instanceof Number number ? number.doubleValue() : 1.0);
            case CELL -> Cell.of(null, Cell.Kind.FLOOR,
                    List.of(new Position(0, 0), new Position(1, 0), new Position(1, 1), new Position(0, 1)),
                    Collections.nCopies(4, new Cell.Neighbour(null, null)),
                    value instanceof Number number ? number.doubleValue() : 0.5);
        };
        return resource.withId(Ids.newId(kind));
    }

    /** An entity named {@code tag} with {@code hp}, to list by filter. */
    static Resource tagged(String tag, int hp) {
        return physical(new Mob("test", tag)).withDamageable(true).withHp((double) hp)
                .withId(Ids.newId(ResourceKind.ENTITY));
    }

    /** At (1, 1), with the mass and radius a stored entity needs. */
    static Entity physical(Entity entity) {
        return entity.withPosition(new Position(1.0, 1.0)).withMass(20.0).withRadius(0.04);
    }

    /** What {@link #resource} put in: the name, the time of an area or the hp of an entity that has one. */
    static Object value(Resource resource) {
        return switch (resource) {
            case Game game -> game.name();
            case Area area -> area.time();
            case Entity entity -> entity.hp() != null ? entity.hp() : entity.name();
            default -> throw new IllegalArgumentException(resource.getClass().getName());
        };
    }

    String create(Resource resource, String parent) {
        tx.executeWithoutResult(status -> store.create(resource, parent));
        return resource.id();
    }

    static String unique() {
        return UUID.randomUUID().toString();
    }

    /** A fresh area id whose batches the wired subscriber receives from now on. */
    String listenedArea() throws Exception {
        String area = "area:" + unique();
        subscriber.listen(area).get(10, TimeUnit.SECONDS);
        return area;
    }

    /** A raw LISTEN connection to read notification payloads as Postgres delivers them. */
    static final class RawListener implements AutoCloseable {
        final Connection c;

        /** LISTENs on each area's channel ({@link Channels#area}), or on {@code channels} as given. */
        RawListener(String... areasOrChannels) throws SQLException {
            c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
            try (Statement s = c.createStatement()) {
                for (String a : areasOrChannels) {
                    s.execute("LISTEN " + (a.startsWith("area:") ? Channels.area(a) : a));
                }
            }
        }

        /** Collects payloads until {@code done} is satisfied or 10 s pass. */
        List<String> collect(Predicate<List<String>> done) throws SQLException {
            List<String> out = new ArrayList<>();
            long deadline = System.currentTimeMillis() + 10_000;
            PGConnection pg = c.unwrap(PGConnection.class);
            while (!done.test(out) && System.currentTimeMillis() < deadline) {
                PGNotification[] ns = pg.getNotifications(200);
                if (ns != null) {
                    for (PGNotification n : ns) {
                        out.add(n.getParameter());
                    }
                }
            }
            return out;
        }

        @Override
        public void close() throws SQLException {
            c.close();
        }
    }
}
