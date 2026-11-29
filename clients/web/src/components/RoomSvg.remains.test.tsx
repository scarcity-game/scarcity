import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { RoomSvg } from './RoomSvg.tsx';

const entity = (id: string, fields: Record<string, unknown>): Resource => ({
  id,
  resourceKind: 'entity',
  version: 1,
  children: [],
  position: { x: 2, y: 2 },
  radius: 0.25,
  ...fields,
});

describe('RoomSvg with a corpse', () => {
  const goblin = entity('entity:goblin', { prototype: 'goblin', name: 'goblin' });
  const corpse = entity('entity:corpse', { prototype: 'corpse', of: 'goblin', name: 'goblin corpse', overlap: true });

  it('draws the corpse under a creature standing on it, whatever the order it came in', () => {
    const { container } = render(<RoomSvg entities={[goblin, corpse]} />);
    const ids = [...container.querySelectorAll('[data-entity-id]')].map((n) => n.getAttribute('data-entity-id'));
    expect(ids.indexOf('entity:corpse')).toBeLessThan(ids.indexOf('entity:goblin'));
  });

  it('draws the dead creature\'s pose, turned, not a disc', () => {
    const { container } = render(<RoomSvg entities={[corpse]} />);
    const mark = container.querySelector('[data-entity-id="entity:corpse"]')!;
    const sprite = mark.querySelector('.sprite-remains')!;
    expect(sprite.getAttribute('transform')).toMatch(/rotate\(\d+\)$/);
    expect(sprite.querySelector('use')!.getAttribute('href')).toMatch(/^#humanoid\.dead\.\d$/);
    expect(mark.querySelector('.sprite-disc')).toBeNull();
  });
});
