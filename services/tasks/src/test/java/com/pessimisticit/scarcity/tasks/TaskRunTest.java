package com.pessimisticit.scarcity.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A run does every task once, whatever the others did, and exits 1 when any failed or threw (#578). */
class TaskRunTest {

    private final List<String> ran = new ArrayList<>();

    private Task task(String name, Task.Outcome outcome) {
        return new Task() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Task.Outcome run() {
                ran.add(name);
                if (outcome == null) {
                    throw new IllegalStateException("database down");
                }
                return outcome;
            }
        };
    }

    private int exitCode(Task... tasks) {
        TaskRun run = new TaskRun(List.of(tasks));
        run.run(null);
        return run.getExitCode();
    }

    @Test
    void allWorkedIsZero() {
        assertThat(exitCode(task("a", new Task.Outcome(3, 0)), task("b", new Task.Outcome(0, 0)))).isZero();
        assertThat(ran).containsExactly("a", "b");
    }

    @Test
    void aFailedItemIsOneAndTheNextTaskStillRuns() {
        assertThat(exitCode(task("a", new Task.Outcome(2, 1)), task("b", new Task.Outcome(0, 0)))).isOne();
        assertThat(ran).containsExactly("a", "b");
    }

    @Test
    void aThrowingTaskIsOneAndTheNextTaskStillRuns() {
        assertThat(exitCode(task("a", null), task("b", new Task.Outcome(0, 0)))).isOne();
        assertThat(ran).containsExactly("a", "b");
    }
}
