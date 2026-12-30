# Performance

How smooth the area view is on a busy level: the floor and walls of a generated level, 40
creatures, 150 stains and 40 corpses. A real browser with the production build, against the
mocked backend of `screenshots/`. Not part of `npm test` or CI: the numbers depend on the
machine. Needs `npm run screenshots:install` once and a graphics card. Run from `clients/web`:

```bash
npm run perf                           # everything
npm run perf -- --slow 4               # the processor 4 times slower, as on a laptop
npm run perf -- --only pan --profile   # also where the script time goes
npm run perf -- --app ../../../other-checkout/clients/web   # another version, to compare
```

## Targets

With `--slow 4`:

- 55 fps or more, whatever is done, with `frame p95 ms` under 34.
- `slowest input ms` under 100: a click or a key shows something by then.
- `longest task ms` under 50, also while a turn arrives.
- The heap is level after the first 150 turns: the log is full by then.

Run it for a change to the map, the panels beside it or what they are told of.

## What makes it slow

- **Painting, before script.** A low frame rate with an idle main thread is the browser
  painting. A fill with a texture (`url(#…)`) is painted afresh for each shape that has it:
  many small shapes with one texture must be one path.
- **A frame of an animation is for the map only** (`useAnimationFrame`). Nothing beside the
  map may depend on it.
- **Marks are memoised,** so their props are the entity itself and plain values. A new object
  or function in them draws every mark again at each frame.
