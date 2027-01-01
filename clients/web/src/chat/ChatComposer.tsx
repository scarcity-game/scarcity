import { sendChat, setChatDraft, type ChatState } from './chatStore.ts';
import { ChatField } from './ChatField.tsx';

/** The field under the messages. Enter sends; what wasn't sent stays, with why beside it. */
export function ChatComposer({ chat, autoFocus }: { chat: ChatState; autoFocus: boolean }) {
  return (
    <div className="chat-composer">
      <ChatField
        label="Chat message"
        autoFocus={autoFocus}
        placeholder="Say something, Enter sends"
        value={chat.draft}
        busy={chat.sending}
        error={chat.sendError}
        onChange={setChatDraft}
        onEnter={() => void sendChat()}
        onEscape={(input) => input.blur()}
      />
    </div>
  );
}
