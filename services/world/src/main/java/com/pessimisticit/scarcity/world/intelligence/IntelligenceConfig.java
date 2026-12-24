package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.MobMemories;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.play.Intents;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.tracing.Tracer;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

/**
 * The intelligence services' side of world: the turn outbox, the service token, the client that POSTs a turn,
 * deciding turns inside an advance, and dispatching the turns owed.
 */
@Configuration(proxyBeanMethods = false)
public class IntelligenceConfig {

    /** The turns owed to intelligence services; a commit that writes one wakes the dispatcher. */
    @Bean
    TurnOutbox turnOutbox(JdbcTemplate jdbc, IntelligenceProperties intelligenceProperties,
            ObjectProvider<TurnDispatcher> turnDispatcher) {
        return new TurnOutbox(jdbc, intelligenceProperties::registered, () -> turnDispatcher.getObject().wake());
    }

    /** What the mobs remember, saved with each advance. */
    @Bean
    MobMemories mobMemories(JdbcTemplate jdbc) {
        return new MobMemories(jdbc);
    }

    @Bean
    WorldServiceToken worldServiceToken(RestClient.Builder builder, IntelligenceProperties intelligenceProperties,
            Clock clock) {
        return new WorldServiceToken(builder, intelligenceProperties, clock);
    }

    @Bean
    IntelligenceClient intelligenceClient(RestClient.Builder builder, IntelligenceProperties intelligenceProperties,
            WorldServiceToken worldServiceToken, Spans spans) {
        return new IntelligenceClient(builder, intelligenceProperties, worldServiceToken, spans);
    }

    @Bean
    IntelligenceDecider intelligenceDecider(IntelligenceProperties intelligenceProperties,
            IntelligenceClient intelligenceClient, Clock clock, Spans spans) {
        return new IntelligenceDecider(intelligenceProperties, intelligenceClient, clock, spans);
    }

    @Bean
    TurnDispatch turnDispatch(AreaRepository areaRepository, MobMemories mobMemories,
            IntelligenceProperties intelligenceProperties,
            IntelligenceClient intelligenceClient, Intents intents,
            PlatformTransactionManager transactionManager, Spans spans) {
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        readOnly.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        return new TurnDispatch(areaRepository, mobMemories, intelligenceProperties, intelligenceClient, intents,
                readOnly, spans);
    }

    @Bean
    TurnDispatcher turnDispatcher(TurnOutbox turnOutbox, TurnDispatch turnDispatch,
            IntelligenceProperties intelligenceProperties, Tracer tracer, MeterRegistry meters, Clock clock) {
        return new TurnDispatcher(turnOutbox, turnDispatch, intelligenceProperties, tracer, meters, clock);
    }
}
