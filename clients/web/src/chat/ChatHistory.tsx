// Every text a message has had, for any reader (docs/chat.md, "History").
import { useEffect, useState } from 'react';
import type { ChatHistory as History } from './chatApi.ts';
import { loadChatHistory } from './chatStore.ts';
import { chatProblem } from './problems.ts';
import { ChatTime } from './ChatTime.tsx';
import { intoSight } from './intoSight.ts';

interface Loaded {
  history?: History;
  error?: string;
}

/** Asked for when opened, again when the message's `revision` changes, and again on `retry`. */
function useHistory(id: number, revision: number) {
  const [loaded, setLoaded] = useState<Loaded>({});
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let current = true;
    loadChatHistory(id).then(
      (history) => current && setLoaded({ history }),
      (err: unknown) => current && setLoaded({ error: chatProblem('History not loaded', err) }),
    );
    return () => {
      current = false;
    };
  }, [id, revision, attempt]);
  function retry() {
    setLoaded({});
    setAttempt((count) => count + 1);
  }
  return { ...loaded, retry };
}

function Texts({ history }: { history: History }) {
  return (
    <ol className="chat-history" aria-label="History of this message" ref={intoSight}>
      {history.revisions.map(({ revision, text, writtenAt }) => (
        <li key={revision}>
          <ChatTime at={writtenAt} /> <span className="chat-text">{text}</span>
        </li>
      ))}
      {history.deletedAt && (
        <li className="chat-hint">
          <ChatTime at={history.deletedAt} /> deleted
        </li>
      )}
    </ol>
  );
}

export function ChatHistory({ id, revision }: { id: number; revision: number }) {
  const { history, error, retry } = useHistory(id, revision);
  if (error) {
    return (
      <div className="chat-history form-error" role="alert">
        {error}{' '}
        <button type="button" onClick={retry}>
          Try again
        </button>
      </div>
    );
  }
  if (!history) return <div className="chat-history chat-hint">Loading history…</div>;
  return <Texts history={history} />;
}
