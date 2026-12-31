/** The scenes of the loading screen: only their addresses are in the bundle, a picture is fetched when picked. */
const SCENES = Object.values(
  import.meta.glob<string>('./stairsArt/*.svg', {
    eager: true,
    query: '?url&no-inline',
    import: 'default',
  }),
);

let lastShown: string | undefined;

/** A scene for one crossing, not the one shown last. */
export function pickStairsArt(): string {
  const others = SCENES.filter((scene) => scene !== lastShown);
  return others[Math.floor(Math.random() * others.length)]!;
}

export function stairsArtShown(scene: string): void {
  lastShown = scene;
}
