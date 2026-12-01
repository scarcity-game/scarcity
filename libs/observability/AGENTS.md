# AGENTS.md: libs/observability

Tracing, metrics and the shared observability configuration for every Java
service, as Spring Boot auto-configuration (package
`com.pessimisticit.scarcity.observability`). A service depends on it and
imports its configuration; it never copies any of it. Lint applies with no
baseline entries. The reasons and the full attribute lists are in
`services/auth/docs/observability.md` (it was built in auth for #18).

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
    service-name: world   # OTel service.name, ECS service.name, `application` metric tag
```
The lib brings actuator, Boot's tracing auto-configuration
(`spring-boot-micrometer-tracing-opentelemetry`), the OTel bridge, the OTLP
exporter and the Prometheus registry. Versions: Boot's, and
`datasource-micrometer.version` (2.3.1) in the root pom. An imported file wins over the one importing it, so
`scarcity-observability.yml` sets no `service-name` default; a service that
needs another value for one of its keys sets the env var.

## What it configures (`ObservabilityAutoConfiguration`)
| applies | beans |
|---|---|
| always | `SemconvClientRequestObservationConvention` (OTel semconv on HTTP client spans), `SemconvClientSpanAttributesHandler` (integer `http.response.status_code`, `server.port`), `Spans` |
| servlet web apps (`Server`) | `SemconvServerRequestObservationConvention`, `SemconvServerSpanAttributesHandler`, `noActuatorServerObservations` |
| datasource-micrometer present (`Jdbc`) | `SemconvQueryObservationConvention` (`db.system`, `db.query.text`), `jdbcOnlyInsideAnotherObservation` |

`jdbcOnlyInsideAnotherObservation` drops JDBC spans that have no parent, so
Flyway's startup queries don't fill the traces. It also means a JDBC call
outside an HTTP request (a scheduled job, a listener thread) is not traced
unless the job opens an observation of its own around the work.

Each convention and handler backs off (`@ConditionalOnMissingBean`) when the
service defines its own. Semconv keys are high-cardinality key-values, so
they reach spans only and metric tags don't change.

`scarcity-observability.yml`: management port 8081, `health,prometheus`
exposed, sampling 1.0, W3C propagation only, no OTLP endpoint unless
`MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` is set, the `application` metric tag, the
datasource-micrometer settings (query spans only, no bind values), and ECS
JSON logs in the `k8s` profile.

## A service's own spans (`Spans`)
`spans.in("world.area.load", () -> load(id))` runs a step in a child span of
the current one: in scope while it runs, an error when it throws, always
ended; `in(name, tags, step)` adds tags, `start(name)` is for a step that
doesn't fit a lambda (the caller ends it). An exception that is an answer
rather than a failure (world's rejected intent) gets a `SpanAnswer` bean in
the service: it tags the span and the span is not marked as an error. Work
that wants a timer as well as a span uses an `Observation` instead
(`Observation.createNotStarted(name, registry).observe(...)`). Don't write
the start/scope/error/end sequence by hand.

Outgoing HTTP clients are observed only when built from Boot's injected
`RestClient.Builder` (never `RestClient.create()`).

## Tests
`mvn -B -f ../../pom.xml -pl libs/observability -am verify` (no Docker).
`ObservabilityAutoConfigurationTest`: which beans apply in a servlet app, a
non-web app without JDBC, and that a service's own convention wins.
`SpansTest`: scope, tags, end, answers tagged, other exceptions errors.
`ObservabilityConfigTest`: the actuator and JDBC predicates. The end-to-end
proof (span attributes, metric tag sets, ECS lines) is auth's
`ObservabilityIntegrationTest` and `EcsLoggingIntegrationTest`.
