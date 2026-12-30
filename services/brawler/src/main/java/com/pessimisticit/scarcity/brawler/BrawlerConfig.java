package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.controller.Slumber;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.hunting.Flight;
import com.pessimisticit.scarcity.hunting.Grab;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import io.micrometer.observation.ObservationRegistry;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Brawler's choices, and what they share, from libs/hunting. */
@Configuration(proxyBeanMethods = false)
class BrawlerConfig {

    @Bean
    Paths paths(ObservationRegistry observations, CommonProperties commonProperties) {
        return new Paths(observations, commonProperties.principal());
    }

    @Bean
    Quarry quarry(Paths paths) {
        return new Quarry(paths);
    }

    @Bean
    Fight fight(Quarry quarry, BrawlerProperties brawlerProperties, CommonProperties commonProperties) {
        return new Fight(quarry, brawlerProperties.stepSettings().maxDistance(), commonProperties);
    }

    @Bean
    Trail trail(Quarry quarry, Paths paths, BrawlerProperties brawlerProperties) {
        return new Trail(quarry, paths, brawlerProperties.stepSettings().maxDistance());
    }

    @Bean
    Roaming roaming(BrawlerProperties brawlerProperties, RandomGenerator rng, Paths paths) {
        return new Roaming(brawlerProperties.stepSettings().maxDistance(), brawlerProperties.searchSettings().maxAge(),
                brawlerProperties.searchSettings().maxHeardAge(), rng, paths);
    }

    @Bean
    Alarm alarm(Quarry quarry, BrawlerProperties brawlerProperties, CommonProperties commonProperties) {
        return new Alarm(quarry, brawlerProperties.alarmSettings().quiet(), commonProperties.allows(Yell.NAME));
    }

    @Bean
    Slumber slumber(BrawlerProperties brawlerProperties, CommonProperties commonProperties) {
        return new Slumber(brawlerProperties.sleepSettings().quiet(), commonProperties.allows(Sleep.NAME));
    }

    @Bean
    Grab grab(Paths paths, BrawlerProperties brawlerProperties) {
        return new Grab(paths, brawlerProperties.stepSettings().maxDistance());
    }

    @Bean
    Withdrawal withdrawal(Fight fight, Trail trail, Paths paths, BrawlerProperties brawlerProperties) {
        return new Withdrawal(fight, trail, new Flight(brawlerProperties.stepSettings().maxDistance(), paths),
                brawlerProperties);
    }

    @Bean
    Rest rest(Grab grab, Slumber slumber, Alarm alarm, Withdrawal withdrawal) {
        return new Rest(grab, slumber, alarm, withdrawal);
    }

    @Bean
    Choice pickUpChoice(Grab grab) {
        return grab.pickUp();
    }

    @Bean
    Choice sleepChoice(Grab grab, Slumber slumber) {
        return grab.before(slumber.choice());
    }

    @Bean
    Choice yellChoice(Grab grab, Slumber slumber, Alarm alarm) {
        return grab.before(slumber.unless(new YellChoice(alarm)));
    }

    @Bean
    Choice strikeChoice(Fight fight, Rest rest) {
        return rest.unless(new FightChoice(Strike.NAME, fight));
    }

    @Bean
    Choice throwChoice(Fight fight, Rest rest) {
        return rest.unless(new FightChoice(Throw.NAME, fight));
    }

    @Bean
    Choice equipChoice(Fight fight, Rest rest) {
        return rest.unless(new FightChoice(EquipAction.NAME, fight));
    }

    @Bean
    Choice drinkChoice(Fight fight, Rest rest) {
        return rest.unless(new FightChoice(DrinkAction.NAME, fight));
    }

    @Bean
    Choice traverseChoice(Trail trail, Rest rest) {
        return rest.unless(new TraverseChoice(trail));
    }

    @Bean
    Choice stepChoice(Fight fight, Quarry quarry, Trail trail, Roaming roaming, Rest rest) {
        return rest.unless(new StepChoice(fight, quarry, trail, roaming));
    }

    @Bean
    Choice waitChoice(Fight fight, Trail trail, Roaming roaming, Rest rest, BrawlerProperties brawlerProperties) {
        return rest.unless(new WaitChoice(fight, trail, roaming, brawlerProperties.waitSettings().duration(),
                brawlerProperties.contemplateSettings()));
    }

    /** What comes before every other choice: a prize in sight, then falling asleep, then yelling, then withdrawing. */
    record Rest(Grab grab, Slumber slumber, Alarm alarm, Withdrawal withdrawal) {

        /** {@code choice}, but not feasible when any of them is. */
        Choice unless(Choice choice) {
            return grab.before(slumber.unless(new CalmChoice(withdrawal.before(choice), alarm)));
        }
    }
}
