package com.pessimisticit.scarcity.chat;

import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Test helper: registers an {@link InMemorySpanExporter} (Boot adds every SpanExporter bean
 * to its BatchSpanProcessor) and offers a flushed lookup.
 */
@TestConfiguration(proxyBeanMethods = false)
public class InMemorySpans {

    @Bean
    InMemorySpanExporter inMemorySpanExporter() {
        return InMemorySpanExporter.create();
    }

    /** Flushes the batch processor and returns everything exported so far. */
    public static List<SpanData> flush(SdkTracerProvider provider, InMemorySpanExporter exporter) {
        provider.forceFlush().join(10, TimeUnit.SECONDS);
        return exporter.getFinishedSpanItems();
    }
}
