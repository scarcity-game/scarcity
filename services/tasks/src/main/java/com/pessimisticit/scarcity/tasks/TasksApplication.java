package com.pessimisticit.scarcity.tasks;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.GameAggregates;
import com.pessimisticit.scarcity.world.db.GameArchive;
import com.pessimisticit.scarcity.world.db.GameStatuses;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The scheduled jobs over the world schema (#578): each run of the k8s CronJob starts this, runs every
 * {@link Task} once ({@link TaskRun}) and exits, 0 when all of them worked and 1 otherwise.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TasksApplication {

    public static void main(String[] args) {
        System.exit(SpringApplication.exit(SpringApplication.run(TasksApplication.class, args)));
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    GameActivity gameActivity(JdbcTemplate jdbc) {
        return new GameActivity(jdbc);
    }

    @Bean
    GameStatuses gameStatuses(ResourceStore resourceStore, GameActivity gameActivity, JdbcTemplate jdbc) {
        return new GameStatuses(resourceStore, gameActivity, new GameAggregates(jdbc));
    }

    @Bean
    GameArchive gameArchive(JdbcTemplate jdbc) {
        return new GameArchive(jdbc);
    }

    /** Only for clearing a closed game's turns: tasks offers no turns and wakes no dispatcher. */
    @Bean
    TurnOutbox turnOutbox(JdbcTemplate jdbc) {
        return TurnOutbox.none(jdbc);
    }
}
