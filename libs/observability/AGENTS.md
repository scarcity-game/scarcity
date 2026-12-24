# AGENTS.md: libs/observability

Tracing, metrics and logging for every Java service, as Spring Boot
auto-configuration. A service depends on it and imports its configuration; it never
copies any of it.

## Using it
```xml
<dependency>
  <groupId>com.pessimistic-it.scarcity</groupId>
  <artifactId>observability</artifactId>
</dependency>
<!-- only with a database: JDBC query spans -->
<dependency>
  <groupId>net.ttddyy.observation</groupId>
  <artifactId>datasource-micrometer-spring-boot</artifactId>
</dependency>
```
```yaml
spring:
  config:
    import: classpath:scarcity-observability.yml
scarcity:
  observability:
    service-name: world
```

- **An imported file wins over the one importing it.** So the shared file has no
  default `service-name`, and a service that needs another value for one of its keys
  sets the environment variable.
- No span is exported unless `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT`
  is set. Spans and log trace ids still exist without it.
- **JDBC outside an observation isn't traced**, so Flyway's startup queries don't fill
  the traces. A scheduled job or a listener thread must open an observation round its
  work to see its queries.
- Bind values never reach spans, since they may be password hashes. Keep it so.
- Semconv attributes are high-cardinality key-values: they go on spans only. Never put
  one on a metric tag.
- Only clients built from the injected `RestClient.Builder` are traced and send
  `traceparent`. Never use `RestClient.create()`.
- A service's own convention or attribute-handler bean replaces this module's.

## A service's own spans
- Run a step in `Spans.in(name, step)`. It scopes the span, marks an error and always
  ends it; don't write that sequence by hand. `Spans.start` is for a step that doesn't
  fit a lambda, and then the caller ends it.
- An exception that is an answer and not a failure, such as world's rejected intent,
  gets a `SpanAnswer` bean, which tags the span instead of marking an error.
- Work that wants a timer as well uses an `Observation`.

`services/auth`'s integration tests prove the whole: span attributes, metric tags and
ECS log lines. Run them after a change here.
