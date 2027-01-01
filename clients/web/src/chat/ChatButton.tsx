import { formatNumber } from '../format/units.ts';
import { CommandButton } from '../keys/CommandButton.tsx';
import type { Windows } from '../windows/useWindows.ts';
import { useChat } from './chatStore.ts';
import { useUnread } from './seen.ts';

/** Opens or closes the chat window, and says how much in it is new: "Chat (2)". */
export function ChatButton({ windows }: { windows: Windows }) {
  const unread = useUnread(useChat());
  return (
    <CommandButton
      command="chat"
      label={unread > 0 ? `Chat (${formatNumber(unread)})` : 'Chat'}
      expanded={windows.isOpen({ kind: 'chat' })}
      onAct={() => windows.toggle({ kind: 'chat' })}
    />
  );
}
