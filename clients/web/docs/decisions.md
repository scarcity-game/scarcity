# clients/web: why the session and forms work as they do

Read before changing the auth flow, form errors or a pinned version.

- **Pins:** jsdom stays on 29.x, because 30 needs Node 24.15 or later and some
  local machines run 24.2. TypeScript stays on 5.x.
- **Login** is POST `/login`, then GET `/me` with the new token, so the client
  never decodes the JWT. If the login after a registration fails, the form
  says the account was created and links to Log in.
- **Restore on load:** a stored session is checked with `/me`. Until then the state is
  `checking`, neither logged in nor out. **A network error or 5xx keeps the
  session**, so an outage doesn't log players out.
- **A 401 ends the session only if it is for the current token**, so a late
  answer for an old token can't log out a newer session.
- **Renewal:** an open page renews its session at two thirds of the token's life, on
  return to a tab whose timers were paused, and after any 401, when it also sends the
  request once more. A 401 comes before the server does anything, so that is safe for
  a POST too. Watching counts as being there, so no key or click is asked for. Only a
  refusal by auth ends the session, never an outage.
- **The page's clock decides only when to renew,** never that a session is over, and
  no two renewals are due within a minute: a wrong clock costs requests, not the login.
- **The refresh token is a cookie that scripts can't read**, shared by all tabs. The
  page says whose session it wants renewed, as another user may have logged in since.
- **Return-to:** `?next=` is user input, so it always goes through `safeReturnTo`.
  Allowed: a same-origin path with exactly one leading `/`. Rejected: `//`,
  backslashes, whitespace, control characters, and `/login` or `/register`.
  Anything else becomes `/`.
- **Logout** forgets the session at once and tells auth never to renew it, without
  waiting for the answer. It navigates home inside one `startTransition`, so
  `RequireAuth` doesn't redirect to `/login?next=...` on the way.
- **Errors:** the server's `detail` wins over the client's own text. A 409 on
  register also marks the Username field and moves focus to it.
- **Validation:** register mirrors the server's credentials policy, counted in
  code points and, for the password, UTF-8 bytes too. Login only checks that both
  fields are filled, and the server decides.
