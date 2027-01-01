import { useRef } from 'react';
import { WindowFrame, type WindowFrameProps } from '../windows/WindowFrame.tsx';
import { ChatPanel } from './ChatPanel.tsx';

/** The chat as a window. Opening it puts the cursor in its field. */
export function ChatWindow(frame: Pick<WindowFrameProps, 'name' | 'windows' | 'onClose'>) {
  const focusWanted = useRef(true);
  return (
    <WindowFrame {...frame} title="Chat">
      <ChatPanel focusWanted={focusWanted} />
    </WindowFrame>
  );
}
