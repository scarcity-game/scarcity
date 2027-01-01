# Chat

Read this if your module sends, stores or shows out-of-character (OOC) chat. Chat is
**never part of the game**: it takes no game time, is not in the area log, and nothing in
the world hears it.

There is **one room for every signed-in user**, whatever game or area they look at.
`services/chat` owns the messages (schema `chat`); `subscriptions` passes them on.

## A message
`{"id":<integer>,"username":"…","text":"…","sentAt":"<ISO 8601 UTC>"}`

- `id` rises with every message. It is the order and the identity: a client that gets one
  twice keeps one. A lower id may arrive after a higher one.
- `username` is the sender's, from the JWT when it was sent.
- `text` is plain text, 1 to 500 code points after trimming, with no control characters: line breaks and
  tabs become spaces. A client shows it as text, never as markup.

## HTTP
Every request needs a user's JWT (`401` without one, `403` for a service token).

|Method|Path|Request|Response|
|---|---|---|---|
|GET|`/api/chat/messages`| |`200 {"messages":[…],"mayDelete":<bool>}`: the newest 100, oldest first|
|POST|`/api/chat/messages`|`{"text":"…"}`|`201` and the message; `400` invalid text; `429` with `Retry-After` over the limit|
|DELETE|`/api/chat/messages/{id}`| |`204`, also when it is already gone; `403` unless the user is an admin|

- **Limit:** 5 messages in 10 s for each user, over every pod.
- **Admins** are the usernames in the service's configuration. `mayDelete` says whether the
  caller is one.
- **Kept for 30 days.** An older message is never served, and is deleted soon after.

## Live
Sent in the transaction that changes the room, on the Postgres channel `chat`; the payload is
the WebSocket frame itself. `subscriptions` passes it unchanged to every socket a user has
authenticated, subscribed to an area or not. Service sockets get none.

- `{"type":"chat","message":{…}}`: a new message, to its sender too.
- `{"type":"chat-deleted","id":<integer>}`: a message an admin deleted.

Frames can be lost (a closed socket, a lost `NOTIFY`) and nothing repairs them. So a client
loads `GET` after **every** `ready` frame, and what it returns replaces everything it holds
from the oldest returned id up, except messages that arrived since it asked.

A message's text never goes in a log line, span or metric.
