package com.pessimisticit.scarcity.tasks;

/** One job of a {@link TaskRun}: it does its work once and says how it went. */
interface Task {

    /** The task's name in logs. */
    String name();

    /** Does the work once. A failure of one item is counted, not thrown; a thrown exception fails the whole task. */
    Outcome run();

    /** What a run did: how many items it changed and how many it failed on. */
    record Outcome(int changed, int failed) {

        boolean ok() {
            return failed == 0;
        }
    }
}
