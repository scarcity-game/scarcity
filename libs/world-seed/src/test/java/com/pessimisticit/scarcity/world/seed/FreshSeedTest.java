package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;

class FreshSeedTest extends DbTest {

    @Test
    void seedAreasNamesTheAreaItCreatedAndNoneTheSecondTime() {
        assertThat(seeder().seedAreas()).containsExactly(WorldIds.DIVE_AREA);

        assertThat(seeder().seedAreas()).isEmpty();
    }

    @Test
    void seedingAgainWritesNothing() {
        seeder().seed();
        long area = version(WorldIds.DIVE_AREA);
        long hermit = version(WorldIds.HERMIT);

        assertThat(seeder().seed()).isFalse();

        assertThat(version(WorldIds.DIVE_AREA)).isEqualTo(area);
        assertThat(version(WorldIds.HERMIT)).isEqualTo(hermit);
        assertThat(JDBC.queryForObject("SELECT count(*) FROM area_log", Long.class)).isZero();
    }

    @Test
    void twoInstancesSeedingAtOnceSeedOnce() throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<CompletableFuture<Boolean>> runs = List.of(1, 2).stream()
                .map(_ -> CompletableFuture.supplyAsync(() -> {
                    awaitQuietly(go);
                    return seeder().seed();
                }))
                .toList();
        go.countDown();

        assertThat(runs.stream().map(CompletableFuture::join))
                .containsExactlyInAnyOrder(true, false);
        // Exactly one game with one area, and the loser left nothing behind.
        assertThat(get(WorldIds.DIVE_GAME).children()).containsExactly(WorldIds.DIVE_AREA);
        assertThat(JDBC.queryForObject("SELECT count(*) FROM resources WHERE type = 'game'",
                Long.class)).isEqualTo(1);
        assertThat(JDBC.queryForObject("SELECT count(*) FROM resources WHERE type = 'area'",
                Long.class)).isEqualTo(1);
        assertThat(JDBC.queryForObject("SELECT count(*) FROM resources WHERE state->>'prototype' = 'hermit'",
                Long.class)).isEqualTo(1);
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
