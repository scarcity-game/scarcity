import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { lookOf } from './choice.ts';
import { manifest } from './manifest.ts';
import { ON_WALL, SPLAT_POOL, stainOf, wallTurnAt } from './stain.ts';

function stain(fields: Record<string, unknown> = {}): Resource {
  return {
    id: 'entity:blood-3',
    resourceKind: 'entity',
    version: 1,
    children: [],
    prototype: 'blood',
    bloodColor: 'red',
    radius: 0.2,
    position: { x: 1, y: 1 },
    ...fields,
  };
}

const SPLATS = manifest.categories[manifest.stains.category]!.states.splat!.frames;

describe('stainOf: a splat for a stain', () => {
  it("is one splat of the decal category, about the stain's radius, at its stage's opacity", () => {
    const look = stainOf(stain(), manifest)!;
    expect(SPLATS).toContain(look.frame);
    expect(look.opacity).toBe(manifest.stains.stages.blood!.opacity);
    const unit = 0.2 / SPLAT_POOL;
    expect(Math.abs(look.scaleY)).toBeGreaterThanOrEqual(0.8 * unit);
    expect(Math.abs(look.scaleY)).toBeLessThanOrEqual(1.2 * unit + 1e-12);
    expect(look.scaleX / Math.abs(look.scaleY)).toBeGreaterThanOrEqual(1);
    expect(look.scaleX / Math.abs(look.scaleY)).toBeLessThanOrEqual(1.5 + 1e-12);
  });

  it('points the way the blood flew: its direction, y flipped on screen', () => {
    expect(stainOf(stain({ direction: 0 }), manifest)!.turn).toBeCloseTo(0);
    expect(stainOf(stain({ direction: Math.PI / 2 }), manifest)!.turn).toBeCloseTo(-90);
  });

  it('keeps its splat, size and turn as it ages; only the colours and opacity change', () => {
    const fresh = stainOf(stain(), manifest)!;
    const old = stainOf(stain({ prototype: 'bloodstain' }), manifest)!;
    expect([old.frame, old.turn, old.scaleX, old.scaleY]).toEqual([
      fresh.frame,
      fresh.turn,
      fresh.scaleX,
      fresh.scaleY,
    ]);
    expect(old.colours.blood).not.toBe(fresh.colours.blood);
    expect(old.opacity).toBeLessThan(fresh.opacity);
  });

  it('is the colour of the blood, with a darker edge', () => {
    const red = stainOf(stain(), manifest)!.colours;
    const blue = stainOf(stain({ bloodColor: 'blue' }), manifest)!.colours;
    function channel(hex: string, i: number): number {
      return parseInt(hex.slice(i, i + 2), 16);
    }
    expect(channel(red.blood!, 1)).toBeGreaterThan(channel(red.blood!, 5));
    expect(channel(blue.blood!, 5)).toBeGreaterThan(channel(blue.blood!, 1));
    function sum(hex: string): number {
      return channel(hex, 1) + channel(hex, 3) + channel(hex, 5);
    }
    expect(sum(red.outline!)).toBeLessThan(sum(red.blood!));
  });

  it('varies from stain to stain', () => {
    const looks = Array.from({ length: 20 }, (_, i) =>
      stainOf(stain({ id: `entity:blood-${i}` }), manifest)!,
    );
    expect(new Set(looks.map((look) => look.frame)).size).toBeGreaterThan(1);
    expect(new Set(looks.map((look) => look.turn)).size).toBeGreaterThan(10);
    expect(new Set(looks.map((look) => look.colours.blood)).size).toBeGreaterThan(5);
    expect(new Set(looks.map((look) => Math.sign(look.scaleY))).size).toBe(2);
  });

  it('lies along a wall, flattened across it', () => {
    const free = stainOf(stain({ direction: 1 }), manifest)!;
    const onWall = stainOf(stain({ direction: 1 }), manifest, 30)!;
    expect(onWall.turn).toBe(30);
    expect(onWall.scaleX).toBe(free.scaleX);
    expect(onWall.scaleY).toBeCloseTo(free.scaleY * ON_WALL);
  });

  it('is nothing for an entity that is not a stain, and a stain look for lookOf', () => {
    expect(stainOf(stain({ prototype: 'goblin' }), manifest)).toBeUndefined();
    expect(lookOf(stain(), manifest).kind).toBe('stain');
  });
});

describe('wallTurnAt: the face of a wall a stain is on', () => {
  const square = [
    { x: 0, y: 0 },
    { x: 4, y: 0 },
    { x: 4, y: 2 },
    { x: 0, y: 2 },
  ];

  it('is the screen angle of the nearest edge', () => {
    expect(Math.abs(wallTurnAt({ x: 2, y: -0.01 }, square)! % 180)).toBeCloseTo(0);
    expect(Math.abs(wallTurnAt({ x: 4.01, y: 1 }, square)!)).toBeCloseTo(90);
  });

  it('is undefined for no polygon', () => {
    expect(wallTurnAt({ x: 0, y: 0 }, [])).toBeUndefined();
  });
});
