package com.pessimisticit.scarcity.tasks;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

/**
 * Runs every {@link Task} once at startup, one after another, each whatever the others did; the exit code is 1
 * when any of them failed or threw, so the CronJob's run shows as failed.
 */
@Component
class TaskRun implements ApplicationRunner, ExitCodeGenerator {

    private static final Logger LOG = LoggerFactory.getLogger(TaskRun.class);

    private final List<Task> tasks;
    private volatile int exitCode;

    TaskRun(List<Task> tasks) {
        this.tasks = List.copyOf(tasks);
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean ok = true;
        for (Task task : tasks) {
            ok &= run(task);
        }
        exitCode = ok ? 0 : 1;
    }

    private static boolean run(Task task) {
        try {
            Task.Outcome outcome = task.run();
            LOG.info("{}: {} changed, {} failed", task.name(), outcome.changed(), outcome.failed());
            return outcome.ok();
        } catch (RuntimeException e) {
            LOG.error("{} failed", task.name(), e);
            return false;
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
