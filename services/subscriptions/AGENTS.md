# AGENTS.md: services/subscriptions

Holds the clients' WebSockets and passes each one the change batches of its areas,
unchanged, with a checksum on subscribe and at every `checksum-interval`.
Protocol: [`docs/websocket.md`](../../docs/websocket.md); versions and batches:
[`docs/resources.md`](../../docs/resources.md). It owns no schema, never reads
`world`'s tables and doesn't serve `/resources`. It listens only through
[`libs/resource-model`](../../libs/resource-model/AGENTS.md).

## How the server knows the versions
- The first subscriber of an area makes the pod LISTEN on the area's channel,
  **then** load the area from world, with that subscriber's JWT: its versions and
  log head (`/versions`) and the area itself, for `activeEntity`. In the other
  order a batch could fall between the two. The last socket to leave drops it all.
- Batches keep the map current. An update, `created` or stub sets a version, never
  lowering it; `deleted` removes it. `activeEntity` follows the area's updates,
  never an older area version. Checksums come from the map, without calling world.
- The area is read again, with a subscriber's JWT, on a `reload`, on a stub of the
  area itself, and when a batch's `fromLogSeq` is past the known `logSeq` (this pod
  missed one). A failed read keeps the old map.

## Ordering and threads
- A socket joins an area and gets `subscribed` and `checksum` in one critical
  section; a batch is merged and its recipients picked in one critical section. So
  a socket sees every batch after its checksum and none from before it.
- Never call world while holding an area's monitor.
- The LISTEN thread fans out and does the rare re-read above, nothing slower. The
  turn feed's joins and reads run on their own thread, never on the LISTEN thread.
- Sends go through a bounded buffer per socket; a client too slow for it is closed.

## The turn feed
On subscribe it lists, with the socket's JWT, the areas where someone is up in the
open and idle games, and joins those whose `activeEntity` the socket controls.
After that it follows the turn notices of every area, which every pod receives. A
notice to read the area (a reload or a stub) makes it read the area first. A
failed list or join is an `error` frame; a failed read of one area is only logged.
Either way the area's next notice tries again.

## Drain
On `SIGTERM`, before the web server stops, `Drain`:
1. fails readiness, so Envoy drops the pod from the hash ring;
2. with any socket open, waits `drain-delay`;
3. closes the sockets with `1012` in random order, spread over `drain-window`, so
   their clients don't all reconnect at once.

Envoy never moves or closes an open WebSocket, so without step 3 the sockets would
stay until the pod died. The Deployment's `terminationGracePeriodSeconds` must
exceed the delay plus the window plus Spring's own shutdown.

## Routing
- `/api/subscriptions` has its own HTTPRoute
  (`k8s-resources/platform/subscriptions-route.yaml`) with `request: 0s`. That lifts
  Envoy's request timeout and its stream idle timeout, which would cut WebSockets.
- The route's `BackendTrafficPolicy` hashes on the connect URL's `area`, as sent, so
  an area's sockets share a pod. The hash is applied to the HTTP upgrade: a frame
  can't route. A turn-feed socket has no `area` and lands on any pod.
- The hash only saves work. After a scale-up old sockets stay where they are, so two
  pods may serve one area; each keeps its own correct map. Any number of replicas is
  correct.

## Known limits
- No per-user authorization: any authenticated user may subscribe to any area. The
  first subscriber's calls to world are the only check.
- `NOTIFY` isn't durable: what is sent while the LISTEN connection is down is lost.
  Clients see it at the next batch or checksum. If the lost batch was the last one,
  this pod's map stays off until the area's next batch.
- A delete that arrives during an area's first load can be undone by world's older
  answer.
- A subscribe's calls to world block that socket's thread, up to the `world-*`
  timeouts.
- The JWT decoder tolerates 60 s of clock skew; this service doesn't, and closes
  the socket at `exp`.

Settings: `src/main/resources/application.yml` and `SubscriptionsProperties`. Build
and test, from this directory (needs Docker):
`mvn -B -f ../../pom.xml -pl services/subscriptions -am verify`.
