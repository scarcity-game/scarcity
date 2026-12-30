import { describe, expect, it } from 'vitest';
import { waysOf } from './DamageChart.tsx';

const curve = { mode: 2, left: 0.2, right: 0.4, mean: 2.16 };
const crushingCurve = { mode: 3, left: 0.3, right: 0.6, mean: 3.24 };
const CRIT = { name: 'crit', chance: 0.05, damage: 2 };

function ways(procs = [CRIT]) {
  return waysOf({
    hit: {
      ...{ mean: 0.1, sd: 0.7, chance: 0.5, accuracy: 1.7, evasion: 1.5382 },
      crushing: { above: 1.2, chance: 0.1 },
    },
    damage: { mean: 2.4948, plain: curve, crushing: crushingCurve, procs },
  });
}

describe('the ways a hit can turn out', () => {
  it('are plain and crushing, each a crit or not, and add up to one', () => {
    const all = ways();
    const names = ['plain', 'crit', 'crushing', 'crushing crit'];
    expect(all.map(({ name }) => name)).toEqual(names);
    [0.76, 0.04, 0.19, 0.01].forEach((share, i) => expect(all[i]!.share).toBeCloseTo(share, 12));
    expect(all.reduce((sum, { share }) => sum + share, 0)).toBeCloseTo(1, 12);
    expect(all[3]!.curve).toEqual({ mode: 6, left: 0.6, right: 1.2, mean: 6.48 });
  });

  it('average what the server says a hit does', () => {
    const average = ways().reduce((sum, way) => sum + way.share * way.curve.mean, 0);
    expect(average).toBeCloseTo(2.4948, 12);
  });

  it('have no crit without one', () => {
    expect(ways([]).map(({ name }) => name)).toEqual(['plain', 'crushing']);
  });
});
