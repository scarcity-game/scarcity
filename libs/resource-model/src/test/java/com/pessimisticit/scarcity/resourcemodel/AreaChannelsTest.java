package com.pessimisticit.scarcity.resourcemodel;

import static com.pessimisticit.scarcity.resourcemodel.Changes.batch;
import static com.pessimisticit.scarcity.resourcemodel.Changes.change;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** One channel per area, LISTENed only while wanted (#378). */
class AreaChannelsTest extends AbstractDbTest {

    @Autowired
    ChannelPublisher channelPublisher;

    private final BlockingQueue<ChangeBatch> received = new LinkedBlockingQueue<>();

    @BeforeEach
    void listen() throws Exception {
        subscriber.addListener(received::add);
        assertThat(subscriber.awaitListening(Duration.ofSeconds(15))).isTrue();
    }

    @Test
    void aUuidAreaGetsItsHexAndAnyOtherIdAHash() {
        assertThat(Channel.ofArea("area:7f3c0000-0000-4000-8000-00000000000a").name())
                .isEqualTo("area_7f3c0000000040008000" + "00000000000a");
        assertThat(Channel.ofArea("area:1").name()).matches("area_[0-9a-f]{32}")
                .isNotEqualTo(Channel.ofArea("area:2").name());
        assertThat(Channel.ofArea("area:x'; DROP TABLE resources;--").name()).matches("area_[0-9a-f]{32}");
        assertThatThrownBy(() -> new Channel("area_x; DROP TABLE resources"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyTheAreasListenedToArrive() throws Exception {
        String heard = listenedArea();
        String unheard = "area:" + unique();
        tx.executeWithoutResult(_ -> publisher.publish(batch(unheard, List.of(change("entity:1", 1, null)), null)));
        tx.executeWithoutResult(_ -> publisher.publish(batch(heard, List.of(change("entity:1", 1, null)), null)));
        // one connection's notifications arrive in order: once heard's is here, unheard's would be too
        assertThat(areasUntil(heard)).doesNotContain(unheard);
    }

    @Test
    void theLastUnlistenStopsAnAreasBatches() throws Exception {
        String area = listenedArea();
        subscriber.listen(area).get(10, TimeUnit.SECONDS);
        Channel channel = Channel.ofArea(area);
        PostgresChangeSubscriber pg = postgres();

        subscriber.unlisten(area);
        Thread.sleep(300);
        assertThat(pg.activeChannels()).contains(channel);

        subscriber.unlisten(area);
        long deadline = System.currentTimeMillis() + 5_000;
        while (pg.activeChannels().contains(channel) && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertThat(pg.activeChannels()).doesNotContain(channel);
        String marker = listenedArea();
        tx.executeWithoutResult(_ -> publisher.publish(batch(area, List.of(change("entity:1", 1, null)), null)));
        tx.executeWithoutResult(_ -> publisher.publish(batch(marker, List.of(change("entity:1", 1, null)), null)));
        assertThat(areasUntil(marker)).doesNotContain(area);
    }

    private PostgresChangeSubscriber postgres() throws Exception {
        var field = subscriber.getClass().getDeclaredField("postgresChangeSubscriber");
        field.setAccessible(true);
        return (PostgresChangeSubscriber) field.get(subscriber);
    }

    private List<String> areasUntil(String area) throws InterruptedException {
        List<String> seen = new ArrayList<>();
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            ChangeBatch batch = received.poll(200, TimeUnit.MILLISECONDS);
            if (batch != null) {
                seen.add(batch.area());
                if (area.equals(batch.area())) {
                    return seen;
                }
            }
        }
        throw new AssertionError("no batch for " + area);
    }

    @Test
    void aNamedChannelsPayloadsArriveAsSent() throws Exception {
        BlockingQueue<String> payloads = new LinkedBlockingQueue<>();
        Channel channel = new Channel("named_" + unique().replace("-", ""));
        subscriber.subscribe(channel, payloads::add).get(10, TimeUnit.SECONDS);

        tx.executeWithoutResult(status -> channelPublisher.publish(channel, "not {a batch"));

        assertThat(payloads.poll(10, TimeUnit.SECONDS)).isEqualTo("not {a batch");
    }

    @Test
    void namedChannelsAndAreasChannelsCannotStandInForEachOther() {
        assertThatThrownBy(() -> new Channel("area_mine")).isInstanceOf(IllegalArgumentException.class);
        Channel area = Channel.ofArea("area:1");
        assertThatThrownBy(() -> subscriber.subscribe(area, payload -> { }))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
