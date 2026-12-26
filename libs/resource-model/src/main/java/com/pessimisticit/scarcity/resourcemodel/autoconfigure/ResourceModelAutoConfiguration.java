package com.pessimisticit.scarcity.resourcemodel.autoconfigure;

import com.pessimisticit.scarcity.resourcemodel.BatchTracing;
import com.pessimisticit.scarcity.resourcemodel.ChangePublisher;
import com.pessimisticit.scarcity.resourcemodel.ChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.JdbcResourceStore;
import com.pessimisticit.scarcity.resourcemodel.ListenConnectionFactory;
import com.pessimisticit.scarcity.resourcemodel.PostgresChangePublisher;
import com.pessimisticit.scarcity.resourcemodel.PostgresChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.resourcemodel.TraceparentSource;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.tracing.Tracer;
import java.sql.DriverManager;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@AutoConfiguration(
        afterName = {"org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration",
                "org.springframework.boot.micrometer.tracing.autoconfigure.MicrometerTracingAutoConfiguration",
                "org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure."
                        + "OpenTelemetryTracingAutoConfiguration"})
@ConditionalOnClass(JdbcTemplate.class)
@ConditionalOnSingleCandidate(JdbcTemplate.class)
@EnableConfigurationProperties(ResourceChangesProperties.class)
public class ResourceModelAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    ResourceStore resourceStore(JdbcTemplate jdbc) {
        return new JdbcResourceStore(jdbc);
    }

    @Bean
    @ConditionalOnMissingBean
    ChangePublisher changePublisher(JdbcTemplate jdbc, ObjectProvider<TraceparentSource> traceparent) {
        return new PostgresChangePublisher(jdbc, traceparent.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "scarcity.resource-changes", name = "listen", havingValue = "true")
    ChangeSubscriber changeSubscriber(DataSource dataSource, ResourceChangesProperties props) {
        ListenConnectionFactory factory = () -> {
            if (props.getUrl() != null) {
                return DriverManager.getConnection(props.getUrl(), props.getUsername(), props.getPassword());
            }
            if (dataSource instanceof HikariDataSource hds) {
                return DriverManager.getConnection(hds.getJdbcUrl(), hds.getUsername(), hds.getPassword());
            }
            return dataSource.getConnection();
        };
        return new LifecycleSubscriber(new PostgresChangeSubscriber(factory));
    }

    /** Only evaluated when micrometer-tracing is present; keeps its classes out of the core path. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Tracer.class)
    static class TracingConfiguration {
        @Bean
        @ConditionalOnBean(Tracer.class)
        @ConditionalOnMissingBean
        TraceparentSource traceparentSource(Tracer tracer) {
            return new BatchTracing(tracer);
        }
    }
}
