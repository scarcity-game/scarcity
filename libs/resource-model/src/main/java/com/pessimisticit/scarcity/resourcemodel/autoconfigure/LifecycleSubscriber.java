package com.pessimisticit.scarcity.resourcemodel.autoconfigure;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.ChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.PostgresChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.TurnNotice;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.springframework.context.SmartLifecycle;

/** Starts/stops the subscriber with the application context. */
final class LifecycleSubscriber implements ChangeSubscriber, SmartLifecycle {
    private final PostgresChangeSubscriber postgresChangeSubscriber;
    private volatile boolean running;

    LifecycleSubscriber(PostgresChangeSubscriber postgresChangeSubscriber) {
        this.postgresChangeSubscriber = postgresChangeSubscriber;
    }

    @Override
    public void addListener(Consumer<ChangeBatch> listener) {
        postgresChangeSubscriber.addListener(listener);
    }

    @Override
    public void addTurnListener(Consumer<TurnNotice> listener) {
        postgresChangeSubscriber.addTurnListener(listener);
    }

    @Override
    public CompletableFuture<Void> listen(String areaId) {
        return postgresChangeSubscriber.listen(areaId);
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
