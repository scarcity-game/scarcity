import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { HealthMeter } from './UnitFrame.tsx';

function show(keys: Record<string, unknown>) {
  const entity: Resource = {
    ...{ id: 'entity:e', resourceKind: 'entity', version: 1, children: [], damageable: true },
    ...keys,
  };
  return render(<HealthMeter entity={entity} />).container;
}

describe('HealthMeter', () => {
  it('is a meter of the hp out of the most', () => {
    show({ hp: 2, maxHp: 10 });
    const meter = screen.getByRole('meter', { name: 'HP' });
    expect(meter).toHaveTextContent('HP 2 / 10');
    expect(meter).toHaveAttribute('aria-valuenow', '2');
    expect(meter).toHaveAttribute('data-band', 'low');
    expect(meter.querySelector('.health-meter-fill')).toHaveStyle({ width: '20%' });
  });

  it('is only the number when the most is unknown, and nothing for what has no hp', () => {
    expect(show({ hp: 7.5 })).toHaveTextContent('HP 7.5');
    expect(screen.queryByRole('meter')).toBeNull();
    expect(show({ hp: 7.5, damageable: false })).toBeEmptyDOMElement();
  });
});
