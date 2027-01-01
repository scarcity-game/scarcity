package com.pessimisticit.scarcity.resourcemodel.autoconfigure;

import com.pessimisticit.scarcity.resourcemodel.ChannelPublisher;
import com.pessimisticit.scarcity.resourcemodel.PostgresChannelPublisher;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Publishing on named channels. Apart from {@link ResourceModelAutoConfiguration}, so a service with no resources
 * can exclude that one and keep this.
 */
@AutoConfiguration(afterName = "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration")
@ConditionalOnClass(JdbcTemplate.class)
@ConditionalOnSingleCandidate(JdbcTemplate.class)
public class ChannelAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    ChannelPublisher channelPublisher(JdbcTemplate jdbc) {
        return new PostgresChannelPublisher(jdbc);
    }
}
