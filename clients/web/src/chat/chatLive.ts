// The chat's side of the area view: whose it is, and what the subscriptions socket tells it.
import { useLayoutEffect } from 'react';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { SubscriptionsHandlers } from '../ws/subscriptionsClient.ts';
import { enterChat, loadChat, receiveChatFrame } from './chatStore.ts';

export const chatHandlers: SubscriptionsHandlers = {
  onSubscribed: () => void loadChat(),
  onChat: receiveChatFrame,
};

/**
 * Makes the chat that of `gameId` and the signed-in user; for a view behind `RequireAuth` that runs
 * the socket. Before the paint, so that no other game's room is ever on the screen.
 */
export function useChatSession(gameId: string): void {
  const { user, authRequest } = useAuth();
  const id = user?.id;
  const username = user?.username;
  useLayoutEffect(() => {
    if (id !== undefined && username !== undefined) {
      enterChat({ id, username }, gameId, authRequest);
    }
  }, [id, username, gameId, authRequest]);
}
