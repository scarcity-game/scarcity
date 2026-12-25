import { describe, expect, it } from 'vitest';
import { arrowTarget, isArrowKey, lengthOf, toward } from './steps.ts';

const from = { x: 2, y: 3 };

describe('toward', () => {
  it('is the target when it is near enough, exactly', () => {
    expect(toward(from, { x: 5, y: 7 }, 5)).toEqual({ x: 5, y: 7 });
  });

  it('is the limit on the way there when it is further', () => {
    const to = toward(from, { x: 8, y: 11 }, 5)!;
    expect(to.x).toBeCloseTo(5);
    expect(to.y).toBeCloseTo(7);
  });

  it('is null for a zero-length step', () => {
    expect(toward(from, from, 5)).toBeNull();
    expect(toward(from, { x: 5, y: 7 }, 0)).toBeNull();
  });
});

describe('lengthOf', () => {
  it('adds up the legs', () => {
    expect(lengthOf(from, [])).toBe(0);
    expect(
      lengthOf(from, [
        { x: 5, y: 7 },
        { x: 5, y: 9 },
      ]),
    ).toBe(7);
  });
});

describe('arrowTarget', () => {
  it('is 1 m in the arrow direction, up being north (y up)', () => {
    expect(arrowTarget('ArrowUp', from)).toEqual({ x: 2, y: 4 });
    expect(arrowTarget('ArrowDown', from)).toEqual({ x: 2, y: 2 });
    expect(arrowTarget('ArrowLeft', from)).toEqual({ x: 1, y: 3 });
    expect(arrowTarget('ArrowRight', from)).toEqual({ x: 3, y: 3 });
    expect(arrowTarget('w', from)).toBeNull();
    expect(isArrowKey('ArrowUp')).toBe(true);
    expect(isArrowKey('Enter')).toBe(false);
  });
});
