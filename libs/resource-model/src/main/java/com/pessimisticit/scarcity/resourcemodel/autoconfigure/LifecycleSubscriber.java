package com.pessimisticit.scarcity.resourcemodel.autoconfigure;

import com.pessimisticit.scarcity.resourcemodel.ChangeListener;
import com.pessimisticit.scarcity.resourcemodel.ChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.Channel;
import com.pessimisticit.scarcity.resourcemodel.PayloadListener;
import com.pessimisticit.scarcity.resourcemodel.PostgresChangeSubscriber;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.springframework.context.SmartLifecycle;

/** Starts/stops the subscriber with the application context. */
final class LifecycleSubscriber implements ChangeSubscriber, SmartLifecycle {
    private final PostgresChangeSubscriber postgresChangeSubscriber;
    private volatile boolean running;

    LifecycleSubscriber(PostgresChangeSubscriber postgresChangeSubscriber) {
        this.postgresChangeSubscriber = postgresChangeSubscriber;
    }

    @Override
    public void addListener(ChangeListener listener) {
        postgresChangeSubscriber.addListener(listener);
    }

    @Override
    public CompletableFuture<Void> listen(String areaId) {
        return postgresChangeSubscriber.listen(areaId);
    }

    @Override
    public CompletableFuture<Void> subscribe(Channel channel, PayloadListener listener) {
        return postgresChangeSubscriber.subscribe(channel, listener);
    }

    @Override
    public void unlisten(String areaId) {
        postgresChangeSubscriber.unlisten(areaId);
    }

    @Override
    public boolean isListening() {
        return postgresChangeSubscriber.isListening();
    }

    @Override
    public boolean awaitListening(Duration timeout) throws InterruptedException {
        return postgresChangeSubscriber.awaitListening(timeout);
    }

    @Override
    public void start() {
        postgresChangeSubscriber.start();
        running = true;
    }

    @Override
    public void stop() {
        postgresChangeSubscriber.stop();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
