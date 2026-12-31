import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { RoomSvg } from './RoomSvg.tsx';
import { appearanceFor, drawnAs } from '../sprites/appearanceFixture.ts';

function entity(id: string, fields: Record<string, unknown>): Resource {
  return {
    id,
    resourceKind: 'entity',
    version: 1,
    children: [],
    position: { x: 2, y: 2 },
    radius: 0.25,
    ...fields,
  };
}

describe('RoomSvg with a corpse', () => {
  const goblin = entity('entity:goblin', { ...drawnAs('goblin'), name: 'goblin' });
  const corpse = entity('entity:corpse', {
    prototype: 'corpse',
    of: 'goblin',
    appearance: appearanceFor('goblin'),
    name: 'goblin corpse',
    overlap: true,
  });

  it('draws the corpse under a creature standing on it, whatever the order it came in', () => {
    const { container } = render(<RoomSvg entities={[goblin, corpse]} />);
    const ids = [...container.querySelectorAll('[data-entity-id]')].map((element) =>
      element.getAttribute('data-entity-id'),
    );
    expect(ids.indexOf('entity:corpse')).toBeLessThan(ids.indexOf('entity:goblin'));
  });

  it("draws the dead creature's pose, turned, not a disc", () => {
    const { container } = render(<RoomSvg entities={[corpse]} />);
    const mark = container.querySelector('[data-entity-id="entity:corpse"]')!;
    const sprite = mark.querySelector('.sprite-remains')!;
    expect(sprite.getAttribute('transform')).toMatch(/rotate\(\d+\)$/);
    expect(sprite.querySelector('use')!.getAttribute('href')).toMatch(/^#humanoid\.dead\.\d$/);
    expect(mark.querySelector('.sprite-disc')).toBeNull();
  });
});

describe('RoomSvg with stains', () => {
  function blood(id: string, prototype: string, fields: Record<string, unknown> = {}) {
    return entity(id, { prototype, bloodColor: 'red', overlap: true, radius: 0.15, ...fields });
  }
  function order(entities: Resource[]) {
    const { container } = render(<RoomSvg entities={entities} />);
    return [...container.querySelectorAll('[data-entity-id]')].map((element) =>
      element.getAttribute('data-entity-id'),
    );
  }

  it('draws stains under corpses and creatures, the oldest stage lowest', () => {
    const goblin = entity('entity:goblin', { ...drawnAs('goblin') });
    const corpse = entity('entity:corpse', {
      prototype: 'corpse',
      of: 'goblin',
      appearance: appearanceFor('goblin'),
      overlap: true,
    });
    const ids = order([
      goblin,
      corpse,
      blood('entity:fresh', 'blood'),
      blood('entity:old', 'bloodstain'),
      blood('entity:dry', 'dried-blood'),
    ]);
    expect(ids).toEqual([
      'entity:old',
      'entity:dry',
      'entity:fresh',
      'entity:corpse',
      'entity:goblin',
    ]);
  });

  it('draws stains over what covers the ground, and under stairs and stashes', () => {
    function fixed(prototype: string) {
      return entity(`entity:${prototype}`, { entityKind: 'fixed', prototype, overlap: true });
    }
    const ids = order([
      fixed('stairs-down'),
      fixed('stash'),
      blood('entity:fresh', 'blood', { entityKind: 'fixed' }),
      blood('entity:old', 'bloodstain', { entityKind: 'fixed' }),
      fixed('lichen'),
      fixed('puddle'),
    ]);
    expect(ids).toEqual([
      'entity:lichen',
      'entity:puddle',
      'entity:old',
      'entity:fresh',
      'entity:stairs-down',
      'entity:stash',
    ]);
  });

  it('draws a splat turned the way the blood flew', () => {
    const { container } = render(
      <RoomSvg entities={[blood('entity:b', 'blood', { direction: Math.PI })]} />,
    );
    const sprite = container.querySelector('[data-entity-id="entity:b"] .sprite-stain')!;
    expect(sprite.getAttribute('transform')).toMatch(/rotate\(-180\)/);
    expect(sprite.querySelector('use')!.getAttribute('href')).toMatch(/^#splatter\.splat\.\d$/);
  });

  it("draws blood on a wall along the wall's face", () => {
    const wall = entity('entity:wall', {
      prototype: 'wall',
      position: undefined,
      radius: undefined,
      polygon: [
        { x: 0, y: 0 },
        { x: 4, y: 0 },
        { x: 4, y: 4 },
        { x: 0, y: 4 },
      ],
    });
    const onWall = blood('entity:b', 'blood', {
      position: { x: 4, y: 2 },
      on: 'entity:wall',
      direction: 0,
    });
    const { container } = render(<RoomSvg entities={[wall, onWall]} />);
    const sprite = container.querySelector('[data-entity-id="entity:b"] .sprite-stain')!;
    expect(sprite.getAttribute('transform')).toMatch(/rotate\(-?90\)/);
  });
});
