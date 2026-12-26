# Screenshots

Pictures of the client for a PR's description, taken in a real browser against a
**mocked** backend: no world, auth or Postgres is needed. Not part of `npm test`
or CI. Run from `clients/web`:

```bash
npm ci
npm run screenshots:install   # once: downloads Chromium for Playwright
npm run screenshots           # every scene, wide and small
npm run screenshots -- --only descent,games --full-page
```

Each scene is written as `<scene>-wide.png` and `<scene>-small.png`; small is the
smallest supported window.

| option        | meaning                                                                                                                    |
| ------------- | -------------------------------------------------------------------------------------------------------------------------- |
| `--only a,b`  | only these scenes                                                                                                          |
| `--out dir`   | where to write (default `screenshots/out/`, git ignored)                                                                   |
| `--full-page` | the whole page, not the viewport                                                                                           |
| `--dark`      | the browser prefers a dark colour scheme                                                                                   |
| `--app dir`   | serve another checkout of `clients/web` (its `node_modules` installed or linked); fixtures and scenes still come from here |

- **A new scene** is one entry in `scenes.ts`: a name and a `show` function that
  drives the open page into the state to photograph. A screen other than the test
  room gives its own `path` and `title`, and `bare` if it has no entities.
- The mocked world is in `fixtures.ts`. A request the mock can't answer gets a
  404 and is printed as `unmocked:`; add it to `reply()` in `mock.ts`.
- **Look at every PNG.** Blank, an error page or a cut-off view means retake.
- Take the "before" from `origin/main`, with `--app` on a checkout without your
  change.

## Publishing

Images live on the orphan branch `pr-assets`, under `<pr number>/`, never on the
PR's branch. Use a worktree, so your own checkout is untouched. From the repo root:

```bash
git fetch origin pr-assets
git worktree add ../pr-assets-wt origin/pr-assets --detach
mkdir -p ../pr-assets-wt/<pr>
cp clients/web/screenshots/out/*.png ../pr-assets-wt/<pr>/
cd ../pr-assets-wt
git add <pr>
git commit -m "screenshots for #<pr>"
git push origin HEAD:pr-assets
cd - && git worktree remove ../pr-assets-wt
```

Link each image by its raw URL:
`![games, wide](https://github.com/scarcity-game/scarcity/raw/pr-assets/<pr>/games-wide.png)`.
Give a "before" its own name (`before-games-wide.png`). If a review changes the
UI, push new images under new names and update the description.
