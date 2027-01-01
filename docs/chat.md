# Chat

Read this if your module sends, stores or shows out-of-character (OOC) chat. Chat is
**never part of the game**: it takes no game time and nothing in the world hears it. It has
**nothing to do with the logs** (`log.md`): no category, type or level, and a client shows it
apart from them.

There is **one room per game** (`games.md`), never one for the whole site. Whoever can open the
game is in it, whatever area of it they look at, players and spectators alike.
`services/chat` owns the messages (schema `chat`); `subscriptions` passes them on.
There are no roles: **a user edits and deletes their own messages, and nobody else's.**

## A message
`{"id":<integer>,"revision":<integer>,"speaker":"…","text":"…","sentAt":"<ISO 8601 UTC>","editedAt":"…","deletedAt":"…"}`

- `id` rises with every message. It is the order and the identity. A lower id may arrive
  after a higher one.
- `revision` is 1 when sent and +1 with each edit and the deletion. Of two copies of a
  message, the higher revision is the message.
- `speaker` is the sender's username, from the JWT when it was sent. Names are unique and never
  change, so a client knows its user's own messages by it; the server checks the JWT's `sub`.
- `text` is plain text, 1 to 500 code points after trimming, with no control characters: line breaks and
  tabs become spaces. A client shows it as text, never as markup.
- `editedAt` is left out of a message that was never edited.
- **A deletion is soft.** The message keeps its place, with `deletedAt` and without `text`. It
  can't be edited or brought back.

## History
**Every revision of a message's text stays readable by everyone who enters the game**, those of a
deleted message too, as long as the message is kept. A client says so where a user deletes.

## HTTP
Every request needs a user's JWT (`401` without one, `403` for a service token).

Paths are under `/api/chat/games/{game id}`, the id as in `game:7f3c…`. A game that `world`
doesn't show the caller is a `404` for every one of them, and so is a message of another game.

|Method|Path|Request|Response|
|---|---|---|---|
|GET|`/messages`| |`200 {"messages":[…]}`: the newest 100 of the game, deleted ones included, oldest first|
|POST|`/messages`|`{"text":"…"}`|`201` and the message|
|PUT|`/messages/{id}`|`{"text":"…"}`|`200` and the message; the same text again changes nothing; `409` when it is deleted|
|DELETE|`/messages/{id}`| |`200` and the message, also when it is deleted already|
|GET|`/messages/{id}/history`| |`200 {"revisions":[{"revision":1,"text":"…","writtenAt":"…"}],"deletedAt":"…"}`: every text it has had, oldest first; `deletedAt` only if it is deleted|

- `400` for an invalid text, `403` for another user's message, `404` for one that isn't there.
- **Limit:** 5 messages and edits together in 10 s for each user, over every game and pod; then `429`
  with `Retry-After`.
- **Kept for 30 days** from `sentAt`, whatever was edited since. An older message and its
  history are never served, and are deleted for good soon after.

## Live
Sent in the transaction that changes the room, on the Postgres channel `chat`; the payload is
the WebSocket frame itself. `subscriptions` passes it unchanged to every user's socket that is
subscribed to an area of that game, from its `subscribed` frame on. Service sockets get none.

`{"type":"chat","game":"game:…","message":{…}}` is a message as it is now: a new one, an edited one or a deleted
one. Its sender gets it too.

Frames can be lost (a closed socket, a lost `NOTIFY`) and nothing repairs them. So a client
loads `GET` after **every** `subscribed` frame, and merges whatever it gets, from either, by id and
revision.

A message's text never goes in a log line, span or metric.
