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
- **Expiry** uses the client's clock. It is checked by a timer, when the tab
  regains focus and before each `authRequest`, because background tabs throttle
  timers.
- **Return-to:** `?next=` is user input, so it always goes through `safeReturnTo`.
  Allowed: a same-origin path with exactly one leading `/`. Rejected: `//`,
  backslashes, whitespace, control characters, and `/login` or `/register`.
  Anything else becomes `/`.
- **Logout** is client side only; a JWT can't be revoked. It clears the session
  and navigates home inside one `startTransition`, so `RequireAuth` doesn't
  redirect to `/login?next=...` on the way.
- **Errors:** the server's `detail` wins over the client's own text. A 409 on
  register also marks the Username field and moves focus to it.
- **Validation:** register mirrors the server's credentials policy, counted in
  code points and, for the password, UTF-8 bytes too. Login only checks that both
  fields are filled, and the server decides.
