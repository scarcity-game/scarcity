# WebSocket protocol between `subscriptions` and clients

Read this if your module serves or consumes the subscription socket. The version
rules a client applies to what it receives are in
[`resources.md`](resources.md). How the server works inside is in
[`services/subscriptions/AGENTS.md`](../services/subscriptions/AGENTS.md).

## Endpoint
`wss://scarcity.pessimistic-it.com/api/subscriptions/ws?area=<area id>`. JSON text
frames, one object per frame, each with a `type`. Both sides ignore unknown
fields. Browsers can't set headers on a WebSocket, so the JWT travels in the
first frame. Any `Origin` is accepted, as no cookies are involved.

- **One area per socket.** The `area` in the URL is the socket's area, and it may
  subscribe only to that one. Crossing stairs is a new socket for the new area.
  Viewing several areas is one socket each.
- **Send the id unencoded** (`?area=area:7f3c…`). The router hashes the value as
  sent, so two clients that encode it differently land on different pods.
- A socket with no `area` is a **turn-feed socket**: the feed spans areas, so any
  pod serves it. Subscribing such a socket to an area works but isn't routed. No
  client should rely on it.

## Client to server
- `{"type":"auth","token":"<jwt>"}`: the first frame, within 5 s.
- `{"type":"subscribe","area":"area:…"}` and `{"type":"unsubscribe","area":"…"}`.
- `{"type":"subscribe","turns":true}` and `{"type":"unsubscribe","turns":true}`:
  the **turn feed**. The server subscribes the socket to every area whose
  `activeEntity` it controls, now and whenever that comes to be, areas made later
  included. Each such area then behaves as if the socket had subscribed to it.
  Unsubscribing the feed leaves the areas it joined. This is how an npc service
  hears its turns. An intelligence service holds no socket: `world` POSTs it its
  turns (`actions.md`, "Intelligence services").
- `{"type":"ping"}`: about every 25 s, to keep NAT entries on the way alive.

## Server to client
The socket carries changes, turns and control frames, never the area's current
state. A client loads the area and what is in it by `GET`
(`resources.md`, "Generic resource API"), then keeps it current from the deltas.

- `{"type":"ready","user":"<sub>","username":"…"}` after a valid `auth`. For a
  service token, `user` is the principal and `username` is `null`.
- `{"type":"subscribed","area":"…"}`, immediately followed by a `checksum`. The
  client then loads the area if it doesn't hold it.
  `{"type":"subscribed","turns":true}` answers the turn feed, and the areas it
  joins follow, each with its own `subscribed`.
- `{"type":"checksum","area":"…","checksum":"<8 hex>","logSeq":<seq>}`: the
  checksum of the server's versions of everything in the area (`resources.md`,
  "Versions"), on subscribe and about every 30 s. The client computes the same
  over what it holds and resyncs on a mismatch, or when its own last `logSeq` is
  lower. `logSeq` is left out until the server knows one. The server is the
  source of truth: a client never sends its versions.
- `{"type":"changes","area":"…","changes":[<update | created | deleted | stub>],"fromLogSeq":<seq>,"logSeq":<seq>,"part":<n>,"parts":<n>,"traceparent":"…"}`:
  a published batch as is, one per advance, or one per part of a split batch
  (`resources.md`, "Change notifications over Postgres `LISTEN/NOTIFY`"). A client
  whose last `logSeq` isn't the frame's `fromLogSeq` has missed a batch: it
  applies what it can by the version rule, then resyncs.
- `{"type":"reload","area":"…","logSeq":<seq>,"traceparent":"…"}`: an entity
  arrived by stairs, the area is new, or a batch was too big to send. The client
  drops what it holds of the area and loads it again by `GET`.
- `{"type":"turn","area":"…","entity":"entity:…","version":<v>,"since":<time>}`: the
  entity is the area's `activeEntity` and this socket is its controller
  (`actions.md`, "Turns"). A pending entity's controller gets nothing. Send
  `version` as the intent's `ifVersion`. The frame comes after `subscribed` and
  its `checksum`, after each `changes` or `reload` frame, and after each periodic
  `checksum`, which repairs a lost notification. **Duplicates are expected:** act
  on a turn once. A second intent on the same version gets a 409.
- `{"type":"unsubscribed","area":"…"}` (or `"turns":true`), `{"type":"pong"}`.
- `{"type":"error","message":"…"}`: something failed. The socket stays open.

`chat` and `system` are reserved for player chat and server messages (#261). A
client ignores them until their contract is written.

## Close codes
- `4401`: the token is missing, invalid, late or expired. The server closes when
  the JWT's `exp` passes, or when `world` refuses the token.
- `4400`: a frame before `auth` that isn't an `auth` frame.
- `1003`: a binary frame. `1009`: a frame over 64 KB.
- `1012`: the pod is draining. Reconnect.

## Edge cases
- `unsubscribe` always answers `unsubscribed`. Subscribing twice sends
  `subscribed` and `checksum` again.
- These get an `error` and nothing is subscribed: another area than the
  socket's, the turn feed on a socket with an `area`, an invalid or unknown area
  id, and an area `world` can't give now.
- After `auth`, a frame that isn't JSON, has no known `type`, or is a second
  `auth` gets an `error`. To use a new token, open a new socket.

## Reconnecting and resume
- **After `4401`** a user's client gets a new token first (`POST /api/auth/refresh`)
  and then reconnects as below; it stops only when the session is over.
- A socket can close at any time. A client reconnects with a
  back-off that doubles from about 1 s to 30 s, and resets once it is subscribed
  again. **Jitter each wait** to a random point in its upper half: clients cut off
  together would otherwise come back together.
- Resuming needs no extra frame. The client **keeps what it holds**,
  authenticates, subscribes, and compares the `checksum` and `logSeq` that follow
  with its own. If they match it missed nothing, else it resyncs.
- There is no replay of missed frames, so the checksum is the only resume check.

## Drain
A pod that shuts down fails readiness, waits `drain-delay`, then closes its sockets
with `1012` in random order over `drain-window`
(`services/subscriptions/src/main/resources/application.yml`). The Deployment's
`terminationGracePeriodSeconds` must exceed the two together
(`k8s-resources/subscriptions/deployment.yaml`). Detail:
`services/subscriptions/AGENTS.md`, "Drain".

## Routing
`k8s-resources/platform/` has a route of its own for `/api/subscriptions`, which
sends every socket of an area to one pod by hashing the URL's `area`. Its
`timeouts: {request: 0s}` must stay: without it Envoy cuts the WebSockets. Open
sockets don't move when pods are added, so two pods serving one area for a while
is normal and correct. Detail: `services/subscriptions/AGENTS.md`, "Routing".
