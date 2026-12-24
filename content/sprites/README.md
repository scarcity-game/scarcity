# content/sprites

SVG sprites for every Scarcity entity, drawn by category and recoloured by the
appearance the game gives each one. Rules: [`AGENTS.md`](AGENTS.md). Categories:
[`docs/categories.md`](docs/categories.md).

![every appearance and frame on dark and light ground](docs/contact-sheet.png)

```sh
npm ci
npm test                        # check the manifest, the sheets and prototype coverage
npm run preview                 # writes preview.html: open it in a browser
npm run contact-sheet           # writes docs/contact-sheet.svg
npm run draw -- arachnid        # redraw one category, check it, write its sheet view
npm run sheet -- arachnid --png # only the sheet view, docs/sheet-arachnid.png
```
