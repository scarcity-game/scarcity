package com.pessimisticit.scarcity.chat;

import static org.assertj.core.api.Assertions.assertThat;

import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.context.annotation.Import;

/** docs/chat.md: a message's text is in no log line, span or metric, even with debug logging on. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0",
        "logging.level.com.pessimisticit=DEBUG",
        "logging.level.org.springframework.web=DEBUG",
        "logging.level.org.springframework.jdbc=DEBUG",
        "logging.level.net.ttddyy=DEBUG"})
@Import(InMemorySpans.class)
@ExtendWith(OutputCaptureExtension.class)
@AutoConfigureMetrics
@AutoConfigureTracing
class TextNeverLoggedTest extends AbstractChatTest {

    private static final String SECRET = "xyzzyplugh";

    @LocalManagementPort
    int managementPort;
    @Autowired
    InMemorySpanExporter exporter;
    @Autowired
    SdkTracerProvider tracerProvider;

    @Test
    void neitherAcceptedNorRefusedTextShowsUp(CapturedOutput output) throws Exception {
        String ann = TOKENS.user("ann");
        long id = answer(post(ann, SECRET)).path("id").asLong();
        edit(ann, id, SECRET + " edited");
        for (int i = 0; i < 5; i++) {
            post(ann, SECRET);
        }
        history(ann);
        post(TOKENS.user("bob"), SECRET + "\u202E");
        post(TOKENS.user("bob"), SECRET.repeat(100));
        send("POST", MESSAGES, ann, SECRET);
        send("POST", MESSAGES, ann, "{\"text\":\"" + SECRET);
        send("POST", MESSAGES, ann, "{\"text\":[\"" + SECRET + "\"]}");
        edit(TOKENS.user("bob"), id, SECRET);
        delete(ann, id);
        edit(ann, id, SECRET);
        historyOf(ann, id);

        HttpResponse<String> metrics = http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + managementPort + "/actuator/prometheus"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        List<SpanData> spans = InMemorySpans.flush(tracerProvider, exporter);

        assertThat(output.getAll()).contains("pg_advisory_xact_lock").doesNotContain(SECRET);
        assertThat(spans).extracting(SpanData::toString).anyMatch(span -> span.contains("pg_notify"))
                .noneMatch(span -> span.contains(SECRET));
        assertThat(metrics.body()).contains("http_server_requests").doesNotContain(SECRET);
    }
}
