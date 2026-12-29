import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ME, openMap, stubSocket, walkWorld } from '../test/walkWorld.ts';

const actions = ['step', 'rest', 'wait'];
const TO_FULL = { type: 'rest', params: { duration: 60, untilWhole: true } };

beforeEach(stubSocket);
afterEach(() => vi.unstubAllGlobals());

type World = ReturnType<typeof walkWorld>;

/** What the advance did reaches the client: the game time, and the character with `hp`. */
function arrives(world: World, version: number, time: number, hp: number) {
  world.changeArea({ set: { time } });
  world.send([{ id: ME, resourceKind: 'entity', version, set: { hp } }]);
}
async function aWhile() {
  await act(() => new Promise((resolve) => setTimeout(resolve, 80)));
}

describe('resting', () => {
  it('takes the place of waiting, for the time chosen, by its button or its key', async () => {
    const world = walkWorld({ me: { actions } });
    const { svg } = await openMap();
    expect(screen.queryByRole('button', { name: 'Wait' })).toBeNull();
    fireEvent.change(screen.getByLabelText('for'), { target: { value: '15' } });
    fireEvent.click(screen.getByRole('button', { name: 'Rest' }));
    await waitFor(() => expect(world.otherActions).toHaveLength(1));
    arrives(world, 6, 25, 10);
    await waitFor(() => expect(screen.getByRole('button', { name: 'Rest' })).toBeEnabled());
    fireEvent.keyDown(svg, { key: 'r' });
    await waitFor(() => expect(world.otherActions).toHaveLength(2));
    expect(world.otherActions[1]).toEqual({ type: 'rest', params: { duration: 15 } });
  });

  it('to full goes on for as long as each rest runs its course', async () => {
    const world = walkWorld({
      me: { actions, hp: 2 },
      onRest: (index) => (index === 0 ? 70 : 95),
    });
    await openMap();
    fireEvent.click(screen.getByRole('button', { name: 'Rest to full' }));
    await waitFor(() => expect(world.otherActions).toEqual([TO_FULL]));
    arrives(world, 6, 70, 6);
    await waitFor(() => expect(world.otherActions).toEqual([TO_FULL, TO_FULL]));
    // This one ends before its 60 s: healed, or interrupted.
    arrives(world, 7, 95, 8);
    await aWhile();
    expect(world.otherActions).toHaveLength(2);
    expect(screen.getByRole('button', { name: 'Rest to full' })).toBeEnabled();
  });

  it('to full can be stopped, and is not offered to one that is whole', async () => {
    const world = walkWorld({ me: { actions, hp: 2 }, onRest: () => 70 });
    await openMap();
    fireEvent.click(screen.getByRole('button', { name: 'Rest to full' }));
    await waitFor(() => expect(world.otherActions).toHaveLength(1));
    fireEvent.click(screen.getByRole('button', { name: 'Stop resting' }));
    arrives(world, 6, 70, 10);
    await aWhile();
    expect(world.otherActions).toHaveLength(1);
    expect(screen.getByRole('button', { name: 'Rest to full' })).toBeDisabled();
  });
});
