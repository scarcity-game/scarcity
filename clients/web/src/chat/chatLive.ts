// The chat's side of the area view: whose it is, and what the subscriptions socket tells it.
import { useEffect } from 'react';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { SubscriptionsHandlers } from '../ws/subscriptionsClient.ts';
import { forgetChat, loadChat, receiveChat, signInChat } from './chatStore.ts';

export const chatHandlers: SubscriptionsHandlers = {
  onReady: () => void loadChat(),
  onChat: receiveChat,
  onChatDeleted: forgetChat,
};

/** Gives the chat to the signed-in user; for a view behind `RequireAuth` that runs the socket. */
export function useChatSession(): void {
  const { user, authRequest } = useAuth();
  const id = user?.id;
  const username = user?.username;
  useEffect(() => {
    if (id !== undefined && username !== undefined) signInChat({ id, username }, authRequest);
  }, [id, username, authRequest]);
}
