package com.pessimisticit.scarcity.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

class DrainTest {

    final SubscriptionsProperties subscriptionsProperties;
    final SubscriptionsHandler subscriptionsHandler;
    final List<Object> events;
    final Drain drain;

    DrainTest() {
        this.subscriptionsProperties = TestProperties.with("drain-delay", "10ms", "drain-window", "30ms");
        this.subscriptionsHandler = new SubscriptionsHandler(subscriptionsProperties,
                new SocketAuth(null, mock(TaskScheduler.class), subscriptionsProperties), null, null,
                new ObjectMapper());
        this.events = new ArrayList<>();
        ApplicationEventPublisher publisher = events::add;
        this.drain = new Drain(subscriptionsHandler, subscriptionsProperties, publisher);
    }

    static WebSocketSession session(String id, String uri) {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn(id);
        when(session.getUri()).thenReturn(URI.create(uri));
        when(session.isOpen()).thenReturn(true);
        return session;
    }

    @Test
    void stoppingRefusesTrafficThenClosesEverySocketWith1012() throws Exception {
        WebSocketSession sessionA = session("a", "ws://h/api/subscriptions/ws?area=area:x");
        WebSocketSession sessionB = session("b", "ws://h/api/subscriptions/ws");
        subscriptionsHandler.afterConnectionEstablished(sessionA);
        subscriptionsHandler.afterConnectionEstablished(sessionB);
        drain.start();

        drain.stop();

        assertThat(drain.isRunning()).isFalse();
        assertThat(events).singleElement()
                .satisfies(event -> assertThat(((AvailabilityChangeEvent<?>) event).getState())
                        .isEqualTo(ReadinessState.REFUSING_TRAFFIC));
        for (WebSocketSession s : List.of(sessionA, sessionB)) {
            ArgumentCaptor<CloseStatus> status = ArgumentCaptor.forClass(CloseStatus.class);
            verify(s).close(status.capture());
            assertThat(status.getValue().getCode()).isEqualTo(1012);
        }
    }

    @Test
    void withNoSocketOpenItOnlyRefusesTraffic() {
        Drain drainAfterAnHour = new Drain(subscriptionsHandler, TestProperties.with("drain-delay", "1h"), events::add);
        drainAfterAnHour.stop();
        assertThat(events).hasSize(1);
    }

    @Test
    void theSocketsAreaComesFromTheConnectUrl() {
        assertThat(Client.socketArea(session("a", "ws://h/ws?area=area%3Ax"))).isEqualTo("area:x");
        assertThat(Client.socketArea(session("b", "ws://h/ws?area="))).isNull();
        assertThat(Client.socketArea(session("c", "ws://h/ws"))).isNull();
    }

    @Test
    void itStopsBeforeTheWebServer() {
        assertThat(drain.getPhase()).isEqualTo(Integer.MAX_VALUE);
        assertThat(drain.isAutoStartup()).isTrue();
    }
}
