interface Node {
  id: number;
  callFrame: { functionName: string };
  children?: number[];
}
export interface Profile {
  nodes: Node[];
  samples?: number[];
  timeDeltas?: number[];
}

const SHOWN = 14;

/** Milliseconds by function name. */
class Times {
  private readonly ms = new Map<string, number>();

  add(name: string, ms: number): void {
    this.ms.set(name, (this.ms.get(name) ?? 0) + ms);
  }

  top(): string {
    return [...this.ms]
      .filter(([name]) => name !== '(root)' && name !== '(idle)')
      .sort(([, first], [, second]) => second - first)
      .slice(0, SHOWN)
      .map(([name, ms]) => `${name} ${Math.round(ms)}`)
      .join(', ');
  }
}

/** The names of the functions running at a sample, the innermost first. */
class Stacks {
  private readonly byId: ReadonlyMap<number, Node>;
  private readonly parents: ReadonlyMap<number, number>;

  constructor(nodes: readonly Node[]) {
    this.byId = new Map(nodes.map((node) => [node.id, node]));
    this.parents = new Map(
      nodes.flatMap((node) => (node.children ?? []).map((child) => [child, node.id])),
    );
  }

  at(sample: number): string[] {
    const names: string[] = [];
    for (let id: number | undefined = sample; id !== undefined; id = this.parents.get(id))
      names.push(this.byId.get(id)!.callFrame.functionName || '(anonymous)');
    return names;
  }
}

/** The functions with the most time of their own, and with that of what they call. */
export function hottest({ nodes, samples = [], timeDeltas = [] }: Profile): string {
  const stacks = new Stacks(nodes);
  const own = new Times();
  const all = new Times();
  for (const [i, sample] of samples.entries()) {
    const ms = (timeDeltas[i] ?? 0) / 1000;
    const names = stacks.at(sample);
    own.add(names[0]!, ms);
    for (const name of new Set(names)) all.add(name, ms);
  }
  return `  own:   ${own.top()}\n  total: ${all.top()}`;
}
